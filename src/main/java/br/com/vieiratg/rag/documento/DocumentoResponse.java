package br.com.vieiratg.rag.documento;

import java.time.Instant;
import java.util.UUID;

public record DocumentoResponse(
        UUID id,
        String nomeArquivo,
        String hashSha256,
        int paginas,
        int quantidadeChunks,
        StatusDocumento status,
        String mensagemErro,
        Instant criadoEm,
        Instant atualizadoEm) {

    public static DocumentoResponse de(Documento documento) {
        return new DocumentoResponse(
                documento.getId(),
                documento.getNomeArquivo(),
                documento.getHashSha256(),
                documento.getPaginas(),
                documento.getQuantidadeChunks(),
                documento.getStatus(),
                documento.getMensagemErro(),
                documento.getCriadoEm(),
                documento.getAtualizadoEm());
    }
}
