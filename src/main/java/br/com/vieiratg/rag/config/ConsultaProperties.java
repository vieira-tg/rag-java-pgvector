package br.com.vieiratg.rag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rag.consulta")
public record ConsultaProperties(
    int topK,
    int maxTopK,
    double limiarSimilaridade,
    int maxCaracteresTrecho) {
}
