package com.exemplo.rag.comum;

import java.time.Instant;

/**
 * Corpo padrão de erro da API.
 */
public record ErroResponse(
        Instant timestamp,
        int status,
        String erro,
        String detalhe,
        String caminho) {
}
