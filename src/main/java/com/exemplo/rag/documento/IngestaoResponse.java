package com.exemplo.rag.documento;

/**
 * Resultado de uma chamada de ingestão.
 */
public record IngestaoResponse(
        DocumentoResponse documento,
        boolean duplicado,
        int chunksGravados) {
}
