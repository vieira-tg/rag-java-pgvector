package br.com.vieiratg.rag.testsuporte;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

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
