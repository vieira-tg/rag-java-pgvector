package com.exemplo.rag.testsuporte;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;

import com.exemplo.rag.documento.DocumentoRepository;
import com.jayway.jsonpath.JsonPath;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Base de integração com PostgreSQL/pgvector real e modelos falsos.
 *
 * <p>O container é iniciado uma única vez por JVM. O contexto Spring é
 * compartilhado entre as classes de teste; reiniciar o container por classe
 * deixaria o pool apontando para uma porta encerrada.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(ModelosFalsosConfig.class)
public abstract class IntegracaoBase {

    protected static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg18"))
            .withDatabaseName("rag")
            .withUsername("rag")
            .withPassword("rag");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void configurarBanco(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.flyway.placeholders.embedding_dimensions", () -> "768");
    }

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbcTemplate;

    @Autowired
    protected DocumentoRepository documentoRepository;

    @Autowired
    protected FakeChatModel fakeChatModel;

    @BeforeEach
    void limparEstado() {
        jdbcTemplate.execute("TRUNCATE TABLE vector_store, documentos");
        fakeChatModel.resetar();
    }

    protected MvcResult ingerir(String nomeArquivo, byte[] pdf) throws Exception {
        MockMultipartFile arquivo = new MockMultipartFile(
                "arquivo", nomeArquivo, "application/pdf", pdf);
        return mockMvc.perform(multipart("/documentos").file(arquivo)).andReturn();
    }

    protected String ingerirEObterId(String nomeArquivo, byte[] pdf, int statusEsperado) throws Exception {
        MvcResult resultado = ingerir(nomeArquivo, pdf);
        int status = resultado.getResponse().getStatus();
        if (status != statusEsperado) {
            throw new AssertionError("Status inesperado no upload: " + status
                    + " corpo=" + resultado.getResponse().getContentAsString(StandardCharsets.UTF_8));
        }
        return JsonPath.read(resultado.getResponse().getContentAsString(StandardCharsets.UTF_8), "$.documento.id");
    }

    protected byte[] lerPdf(String nome) throws IOException {
        return new ClassPathResource("pdf/" + nome).getContentAsByteArray();
    }

    protected Path caminhoPdfExemplo() {
        return Path.of("data/docs/politica-de-trocas.pdf");
    }
}
