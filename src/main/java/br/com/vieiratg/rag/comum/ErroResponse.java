package br.com.vieiratg.rag.comum;

import java.time.Instant;

public record ErroResponse(
        Instant timestamp,
        int status,
        String erro,
        String detalhe,
        String caminho) {
}
