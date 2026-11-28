package com.exemplo.rag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração dos limites da consulta.
 *
 * @param topK                quantidade padrão de chunks recuperados
 * @param maxTopK             teto permitido para o parâmetro topK
 * @param limiarSimilaridade  similaridade mínima padrão (cosseno)
 * @param maxCaracteresTrecho limite do trecho devolvido nas citações
 */
@ConfigurationProperties(prefix = "rag.consulta")
public record ConsultaProperties(
        int topK,
        int maxTopK,
        double limiarSimilaridade,
        int maxCaracteresTrecho) {
}
