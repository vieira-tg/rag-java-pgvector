package br.com.vieiratg.rag.documento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import br.com.vieiratg.rag.config.IngestaoProperties;
import br.com.vieiratg.rag.documento.DocumentoService.ReservaDocumento;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.core.io.ClassPathResource;

/**
 * Testes unitários do chunking e da idempotência no nível do serviço.
 */
class IngestaoServiceTest {

    private DocumentoService documentoService;
    private VectorStore vectorStore;
    private IngestaoService ingestaoService;

    @BeforeEach
    void configurar() {
        documentoService = mock(DocumentoService.class);
        vectorStore = mock(VectorStore.class);
        IngestaoProperties propriedades = new IngestaoProperties(
                false, "data/docs", 120, 30, 40, Duration.ofMinutes(10));
        ingestaoService = new IngestaoService(documentoService, vectorStore, propriedades);
    }

    @Test
    void dividePorPaginaEPreservaMetadadosParaCitacao() throws Exception {
        byte[] pdf = new ClassPathResource("pdf/politica-de-trocas.pdf").getContentAsByteArray();
        UUID id = UUID.randomUUID();
        Documento documento = Documento.iniciar(id, "politica-de-trocas.pdf", "hash", java.time.Instant.now());
        when(documentoService.reservar(anyString(), anyString(), any(Duration.class)))
                .thenReturn(new ReservaDocumento(documento, false, false));
        when(documentoService.buscar(id)).thenReturn(documento);

        ingestaoService.ingerir("politica-de-trocas.pdf", pdf);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Document>> captor = ArgumentCaptor.forClass(List.class);
        verify(vectorStore).add(captor.capture());
        List<Document> chunks = captor.getValue();

        assertFalse(chunks.isEmpty());
        boolean temPagina1 = false;
        boolean temPagina2 = false;
        int indiceAnterior = -1;

        for (Document chunk : chunks) {
            assertEquals("politica-de-trocas.pdf", chunk.getMetadata().get("arquivo"));
            assertEquals(id.toString(), chunk.getMetadata().get("documentoId"));
            assertTrue(chunk.getMetadata().containsKey("pagina"));
            assertTrue(chunk.getMetadata().containsKey("hash"));
            assertTrue(chunk.getMetadata().containsKey("dataIngestao"));

            int pagina = ((Number) chunk.getMetadata().get("pagina")).intValue();
            int indice = ((Number) chunk.getMetadata().get("chunkIndex")).intValue();
            assertTrue(indice > indiceAnterior, "chunkIndex deve ser crescente");
            indiceAnterior = indice;

            if (pagina == 1) {
                temPagina1 = true;
                assertFalse(chunk.getText().contains("10 dias úteis"),
                        "Chunk da página 1 não pode conter texto exclusivo da página 2");
            }
            if (pagina == 2) {
                temPagina2 = true;
            }
        }

        assertTrue(temPagina1, "deve existir chunk da página 1");
        assertTrue(temPagina2, "deve existir chunk da página 2");
        verify(documentoService).concluir(any(), any(Integer.class), any(Integer.class));
    }

    @Test
    void hashJaProcessadoNaoChamaEmbeddingsNemGravaChunks() throws Exception {
        byte[] pdf = new ClassPathResource("pdf/politica-de-trocas.pdf").getContentAsByteArray();
        UUID id = UUID.randomUUID();
        Documento documento = Documento.iniciar(id, "politica-de-trocas.pdf", "hash", java.time.Instant.now());
        documento.concluir(2, 4, java.time.Instant.now());
        when(documentoService.reservar(anyString(), anyString(), any(Duration.class)))
                .thenReturn(new ReservaDocumento(documento, true, false));

        IngestaoService.ResultadoIngestao resultado = ingestaoService.ingerir("outro-nome.pdf", pdf);

        assertTrue(resultado.duplicado());
        assertEquals(0, resultado.chunksGravados());
        verify(vectorStore, never()).add(any());
    }

    @Test
    void rejeitaArquivoQueNaoEhPdf() {
        byte[] texto = "não sou um pdf".getBytes(StandardCharsets.UTF_8);

        IngestaoInvalidaException erro = assertThrows(
                IngestaoInvalidaException.class,
                () -> ingestaoService.ingerir("falso.pdf", texto));

        assertTrue(erro.getMessage().contains("PDF"));
        verify(vectorStore, never()).add(any());
    }
}
