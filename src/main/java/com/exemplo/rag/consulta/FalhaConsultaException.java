package com.exemplo.rag.consulta;

/**
 * Falha ao chamar o modelo de chat.
 */
public class FalhaConsultaException extends RuntimeException {

    public FalhaConsultaException(String message, Throwable cause) {
        super(message, cause);
    }
}
