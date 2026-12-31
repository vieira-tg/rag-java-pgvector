package br.com.vieiratg.rag.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI openAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("RAG Java + pgvector")
                .description("""
                    API de RAG sobre PDFs com Spring AI, PostgreSQL/pgvector e Ollama.
                    Domínio fictício: Loja Aurora. By Tiago Gonçalves Vieira
                    """)
                .version("1.0.0")
                .license(new License().name("MIT").url("https://opensource.org/licenses/MIT")));
    }
}
