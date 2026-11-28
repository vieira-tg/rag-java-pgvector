package com.exemplo.rag.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração do pipeline de ingestão.
 *
 * @param inicial               ingere os PDFs do diretório na subida
 * @param diretorio             diretório lido na ingestão inicial
 * @param chunkSize             tamanho do chunk em tokens
 * @param chunkOverlap          tokens repetidos entre chunks consecutivos
 * @param minChunkSizeChars     tamanho mínimo de um chunk, em caracteres
 * @param timeoutProcessamento  tempo após o qual um PROCESSANDO é considerado órfão
 */
@ConfigurationProperties(prefix = "rag.ingestao")
public record IngestaoProperties(
        boolean inicial,
        String diretorio,
        int chunkSize,
        int chunkOverlap,
        int minChunkSizeChars,
        Duration timeoutProcessamento) {
}
