package com.exemplo.rag.documento;

import java.time.Instant;
import java.util.UUID;

/**
 * Representação pública do documento. Nunca expõe a entidade JPA.
 */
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

    /**
     * Converte a entidade em DTO. Este é o único ponto que acessa a entidade
     * para montar a resposta HTTP.
     */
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
