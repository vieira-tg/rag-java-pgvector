package br.com.vieiratg.rag.documento;

public record IngestaoResponse(
        DocumentoResponse documento,
        boolean duplicado,
        int chunksGravados) {
}
