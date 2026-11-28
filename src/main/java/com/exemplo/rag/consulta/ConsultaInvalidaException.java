package com.exemplo.rag.consulta;

/**
 * Pergunta inválida para os limites configurados.
 */
public class ConsultaInvalidaException extends RuntimeException {

    public ConsultaInvalidaException(String message) {
        super(message);
    }
}
