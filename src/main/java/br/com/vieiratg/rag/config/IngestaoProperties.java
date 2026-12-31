package br.com.vieiratg.rag.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "rag.ingestao")
public record IngestaoProperties(
        boolean inicial,
        String diretorio,
        int chunkSize,
        int chunkOverlap,
        int minChunkSizeChars,
        Duration timeoutProcessamento) {
}
