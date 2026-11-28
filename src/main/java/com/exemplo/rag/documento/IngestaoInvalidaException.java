package com.exemplo.rag.documento;

/**
 * Entrada inválida para ingestão.
 */
public class IngestaoInvalidaException extends RuntimeException {

    public IngestaoInvalidaException(String message) {
        super(message);
    }

    public IngestaoInvalidaException(String message, Throwable cause) {
        super(message, cause);
    }
}
