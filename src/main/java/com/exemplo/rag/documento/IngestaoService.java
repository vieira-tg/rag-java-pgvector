package com.exemplo.rag.documento;

import com.exemplo.rag.config.IngestaoProperties;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.reader.pdf.PagePdfDocumentReader;
import org.springframework.ai.reader.pdf.config.PdfDocumentReaderConfig;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.Filter;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Orquestra a ingestão de PDFs: validação, hash, leitura por página,
 * chunking, metadados, embeddings e gravação no PgVectorStore.
 */
@Service
public class IngestaoService {

    private static final Logger log = LoggerFactory.getLogger(IngestaoService.class);

    private static final int BYTES_ASSINATURA_PDF = 5;
    private static final String ASSINATURA_PDF = "%PDF-";

    private final DocumentoService documentoService;
    private final VectorStore vectorStore;
    private final IngestaoProperties propriedades;

    public IngestaoService(
            DocumentoService documentoService,
            VectorStore vectorStore,
            IngestaoProperties propriedades) {
        this.documentoService = documentoService;
        this.vectorStore = vectorStore;
        this.propriedades = propriedades;

        // Evita configuração inválida que geraria chunks maiores que o limite.
        if (propriedades.chunkSize() <= 0) {
            throw new IllegalArgumentException("rag.ingestao.chunk-size deve ser maior que zero.");
        }
        if (propriedades.chunkOverlap() < 0 || propriedades.chunkOverlap() >= propriedades.chunkSize()) {
            throw new IllegalArgumentException(
                    "rag.ingestao.chunk-overlap deve ser maior ou igual a zero e menor que chunk-size.");
        }
        if (propriedades.timeoutProcessamento() == null
                || propriedades.timeoutProcessamento().isZero()
                || propriedades.timeoutProcessamento().isNegative()) {
            throw new IllegalArgumentException("rag.ingestao.timeout-processamento deve ser positivo.");
        }
    }

    /**
     * Ingere um PDF recebido por upload. O mesmo hash nunca gera chunks
     * duplicados.
     */
    public ResultadoIngestao ingerir(String nomeArquivo, byte[] conteudo) {
        String nomeSeguro = validarENormalizar(nomeArquivo, conteudo);
        String hash = calcularSha256(conteudo);

        DocumentoService.ReservaDocumento reserva = documentoService.reservar(
                nomeSeguro, hash, propriedades.timeoutProcessamento());
        if (reserva.duplicado()) {
            // O hash já foi processado: devolve o controle existente sem chamar o modelo.
            return new ResultadoIngestao(reserva.documento(), true, 0);
        }

        UUID documentoId = reserva.documento().getId();

        try {
            if (reserva.retentativa()) {
                // Uma tentativa anterior pode ter gravado vetores parciais.
                removerVetores(documentoId);
            }

            Resource recurso = new ByteArrayResource(conteudo) {
                @Override
                public String getFilename() {
                    return nomeSeguro;
                }
            };

            PdfDocumentReaderConfig configuracaoPdf = PdfDocumentReaderConfig.builder()
                    .withPagesPerDocument(1)
                    .build();

            List<Document> paginas = new PagePdfDocumentReader(recurso, configuracaoPdf).read();
            if (paginas.isEmpty()) {
                throw new IngestaoInvalidaException("O PDF não contém páginas com texto extraível.");
            }

            List<Document> chunks = dividirEmChunks(paginas, documentoId, nomeSeguro, hash);
            if (chunks.isEmpty()) {
                throw new IngestaoInvalidaException("O PDF não gerou chunks de texto utilizáveis.");
            }

            // O PgVectorStore gera os embeddings e grava os chunks na tabela vector_store.
            vectorStore.add(chunks);

            documentoService.concluir(documentoId, paginas.size(), chunks.size());
            Documento concluido = documentoService.buscar(documentoId);
            log.info("Documento {} ingerido: {} páginas, {} chunks.", documentoId, paginas.size(), chunks.size());
            return new ResultadoIngestao(concluido, false, chunks.size());
        } catch (RuntimeException ex) {
            // Remove vetores parciais e mantém o controle em FALHA para permitir nova tentativa.
            removerVetoresSilenciosamente(documentoId);
            documentoService.falhar(documentoId, mensagemSeguraDeFalha(ex));
            log.error("Falha ao ingerir documento {}.", documentoId, ex);
            throw new FalhaIngestaoException("Não foi possível indexar o PDF.", ex);
        }
    }

    /**
     * Remove o controle e todos os chunks do documento.
     */
    @Transactional
    public void excluir(UUID documentoId) {
        Documento documento = documentoService.buscar(documentoId);

        // A exclusão por metadado atinge todos os chunks daquele documento.
        vectorStore.delete(filtroDocumento(documento.getId()));
        documentoService.remover(documento.getId());
    }

    private List<Document> dividirEmChunks(
            List<Document> paginas,
            UUID documentoId,
            String nomeArquivo,
            String hash) {
        TokenTextSplitter splitter = TokenTextSplitter.builder()
                .withChunkSize(propriedades.chunkSize())
                .withChunkOverlap(propriedades.chunkOverlap())
                .withMinChunkSizeChars(propriedades.minChunkSizeChars())
                .withMinChunkLengthToEmbed(20)
                .withMaxNumChunks(10_000)
                .withKeepSeparator(true)
                .build();

        List<Document> chunks = new ArrayList<>();
        String dataIngestao = Instant.now().toString();
        int indiceChunk = 0;

        for (Document pagina : paginas) {
            // Divide cada página separadamente para preservar a citação por página
            // e evitar um chunk que comece em uma página e termine em outra.
            List<Document> partesDaPagina = splitter.apply(List.of(pagina));

            for (Document parte : partesDaPagina) {
                String texto = normalizarEspacos(parte.getText());
                if (texto.isBlank()) {
                    continue;
                }

                int numeroPagina = extrairNumeroPagina(parte);
                Map<String, Object> metadados = new HashMap<>(parte.getMetadata());
                metadados.put("documentoId", documentoId.toString());
                metadados.put("arquivo", nomeArquivo);
                metadados.put("pagina", numeroPagina);
                metadados.put("hash", hash);
                metadados.put("dataIngestao", dataIngestao);
                metadados.put("chunkIndex", indiceChunk);

                Document chunk = Document.builder()
                        .text(texto.strip())
                        .metadata(metadados)
                        .build();

                chunks.add(chunk);
                indiceChunk++;
            }
        }

        return chunks;
    }

    /**
     * O PDFBox preserva o espaçamento visual do PDF, o que gera muitas colunas
     * de espaços. A normalização melhora o embedding e deixa as citações legíveis,
     * sem remover a separação entre parágrafos.
     */
    private String normalizarEspacos(String texto) {
        if (texto == null) {
            return "";
        }

        String normalizado = texto.replace('\u00A0', ' ');
        normalizado = normalizado.replaceAll("[\\t\\x0B\\f\\r]+", " ");
        normalizado = normalizado.replaceAll(" {2,}", " ");
        normalizado = normalizado.replaceAll("\\n{3,}", "\n\n");
        return normalizado.strip();
    }

    private int extrairNumeroPagina(Document pagina) {
        Object valor = pagina.getMetadata().get(PagePdfDocumentReader.METADATA_START_PAGE_NUMBER);
        if (valor instanceof Number numero) {
            return numero.intValue();
        }
        return 1;
    }

    private Filter.Expression filtroDocumento(UUID documentoId) {
        return new FilterExpressionBuilder()
                .eq("documentoId", documentoId.toString())
                .build();
    }

    private void removerVetores(UUID documentoId) {
        vectorStore.delete(filtroDocumento(documentoId));
    }

    private void removerVetoresSilenciosamente(UUID documentoId) {
        try {
            removerVetores(documentoId);
        } catch (RuntimeException limpeza) {
            // A falha original é mais relevante; registra a limpeza sem esconder o erro principal.
            log.warn("Não foi possível remover vetores parciais do documento {}.", documentoId, limpeza);
        }
    }

    private String validarENormalizar(String nomeArquivo, byte[] conteudo) {
        if (conteudo == null || conteudo.length == 0) {
            throw new IngestaoInvalidaException("O arquivo PDF está vazio.");
        }
        if (conteudo.length < BYTES_ASSINATURA_PDF
                || !ASSINATURA_PDF.equals(new String(conteudo, 0, BYTES_ASSINATURA_PDF, StandardCharsets.US_ASCII))) {
            throw new IngestaoInvalidaException("O arquivo enviado não é um PDF válido.");
        }

        String nomeSeguro = normalizarNome(nomeArquivo);
        if (!nomeSeguro.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            throw new IngestaoInvalidaException("O nome do arquivo deve terminar com .pdf.");
        }
        return nomeSeguro;
    }

    private String normalizarNome(String nomeArquivo) {
        if (nomeArquivo == null || nomeArquivo.isBlank()) {
            return "documento.pdf";
        }

        String apenasNome;
        try {
            // Remove qualquer diretório informado pelo cliente; o nome não vira caminho no servidor.
            Path caminho = Paths.get(nomeArquivo).getFileName();
            apenasNome = caminho == null ? "documento.pdf" : caminho.toString();
        } catch (InvalidPathException ex) {
            throw new IngestaoInvalidaException("Nome de arquivo inválido.", ex);
        }

        StringBuilder limpo = new StringBuilder();
        for (int i = 0; i < apenasNome.length() && limpo.length() < 255; i++) {
            char caractere = apenasNome.charAt(i);
            // Remove caracteres de controle e separadores que poderiam confundir logs.
            if (caractere >= 32 && caractere != '/' && caractere != '\\') {
                limpo.append(caractere);
            }
        }

        String resultado = limpo.toString().strip();
        return resultado.isEmpty() ? "documento.pdf" : resultado;
    }

    private String calcularSha256(byte[] conteudo) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(conteudo));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 não disponível na JVM.", ex);
        }
    }

    private String mensagemSeguraDeFalha(RuntimeException ex) {
        if (ex instanceof IngestaoInvalidaException) {
            return ex.getMessage();
        }
        return "Falha ao ler, gerar embeddings ou gravar os vetores.";
    }

    /**
     * Resultado interno da ingestão, convertido em DTO pelo controller.
     */
    public record ResultadoIngestao(Documento documento, boolean duplicado, int chunksGravados) {
    }
}
