package com.exemplo.rag.testsuporte;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/**
 * Substitui Ollama/OpenAI nos testes. A seleção de modelos em
 * application-test.yml está como "none".
 */
@TestConfiguration(proxyBeanMethods = false)
public class ModelosFalsosConfig {

    @Bean
    public FakeEmbeddingModel fakeEmbeddingModel() {
        return new FakeEmbeddingModel();
    }

    @Bean
    public FakeChatModel fakeChatModel() {
        return new FakeChatModel();
    }
}
