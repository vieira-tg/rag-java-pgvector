package com.exemplo.rag.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuração do pipeline de ingestão.
 *
 * @param inicial            ingere os PDFs do diretório na subida
 * @param diretorio          diretório lido na ingestão inicial
 * @param chunkSize          tamanho do chunk em tokens
 * @param chunkOverlap       tokens repetidos entre chunks consecutivos
 * @param minChunkSizeChars  tamanho mínimo de um chunk, em caracteres
 */
@ConfigurationProperties(prefix = "rag.ingestao")
public record IngestaoProperties(
        boolean inicial,
        String diretorio,
        int chunkSize,
        int chunkOverlap,
        int minChunkSizeChars) {
}
