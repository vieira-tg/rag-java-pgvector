package br.com.vieiratg.rag.documento;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.vieiratg.rag.testsuporte.IntegracaoBase;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;

/**
 * Idempotência real no PostgreSQL/pgvector.
 */
class IngestaoIdempotenteIntegrationTest extends IntegracaoBase {

    @Test
    void reingerirMesmoArquivoNaoDuplicaChunksERemoverApagaVetores() throws Exception {
        byte[] pdf = lerPdf("politica-de-trocas.pdf");

        MockMultipartFile primeira = new MockMultipartFile(
                "arquivo", "politica-de-trocas.pdf", "application/pdf", pdf);
        String corpoPrimeira = mockMvc.perform(multipart("/documentos").file(primeira))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.duplicado").value(false))
                .andExpect(jsonPath("$.documento.status").value("PROCESSADO"))
                .andExpect(jsonPath("$.documento.paginas").value(2))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        String id = JsonPath.read(corpoPrimeira, "$.documento.id");
        int chunks = JsonPath.read(corpoPrimeira, "$.documento.quantidadeChunks");
        assertTrue(chunks > 0);

        Integer vetoresAntes = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM vector_store", Integer.class);
        Integer documentosAntes = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM documentos", Integer.class);
        assertEquals(chunks, vetoresAntes);
        assertEquals(1, documentosAntes);

        MockMultipartFile segunda = new MockMultipartFile(
                "arquivo", "copia-com-outro-nome.pdf", "application/pdf", pdf);
        String corpoSegunda = mockMvc.perform(multipart("/documentos").file(segunda))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.duplicado").value(true))
                .andExpect(jsonPath("$.chunksGravados").value(0))
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        String idSegunda = JsonPath.read(corpoSegunda, "$.documento.id");
        assertEquals(id, idSegunda);

        Integer vetoresDepois = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM vector_store", Integer.class);
        Integer documentosDepois = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM documentos", Integer.class);
        assertEquals(vetoresAntes, vetoresDepois);
        assertEquals(1, documentosDepois);

        mockMvc.perform(delete("/documentos/{id}", id))
                .andExpect(status().isNoContent());

        Integer vetoresFinais = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM vector_store", Integer.class);
        Integer documentosFinais = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM documentos", Integer.class);
        assertEquals(0, vetoresFinais);
        assertEquals(0, documentosFinais);
    }
}
