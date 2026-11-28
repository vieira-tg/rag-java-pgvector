package com.exemplo.rag.consulta;

import java.util.List;

/**
 * Resposta síncrona da consulta.
 *
 * @param resposta           texto gerado pelo modelo ou fallback
 * @param citacoes           fontes recuperadas
 * @param contextoEncontrado indica se houve ao menos um chunk acima do limiar
 * @param chunksRecuperados  quantidade de chunks usados no prompt
 */
public record RespostaPergunta(
        String resposta,
        List<Citacao> citacoes,
        boolean contextoEncontrado,
        int chunksRecuperados) {
}
