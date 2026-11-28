package com.exemplo.rag.documento;

/**
 * Falha controlada durante a leitura, o embedding ou a gravação dos vetores.
 */
public class FalhaIngestaoException extends RuntimeException {

    public FalhaIngestaoException(String message, Throwable cause) {
        super(message, cause);
    }
}
