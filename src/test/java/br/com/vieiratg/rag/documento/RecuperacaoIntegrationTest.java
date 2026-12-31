package br.com.vieiratg.rag.documento;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.vieiratg.rag.testsuporte.IntegracaoBase;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.ai.vectorstore.filter.FilterExpressionBuilder;
import org.springframework.beans.factory.annotation.Autowired;

/**
 * Recuperação com embeddings determinísticos no pgvector real.
 */
class RecuperacaoIntegrationTest extends IntegracaoBase {

    @Autowired
    private VectorStore vectorStore;

    @Test
    void buscaTopKRetornaTrechoEMetadadosDeCitacao() throws Exception {
        UUID id = UUID.fromString(ingerirEObterId(
                "politica-de-trocas.pdf", lerPdf("politica-de-trocas.pdf"), 201));

        List<Document> resultados = vectorStore.similaritySearch(SearchRequest.builder()
                .query("Qual é o prazo de 30 dias para troca?")
                .topK(3)
                .similarityThreshold(0.0)
                .build());

        assertFalse(resultados.isEmpty());
        boolean encontrouPrazo = false;

        for (Document documento : resultados) {
            assertTrue(documento.getMetadata().containsKey("arquivo"));
            assertTrue(documento.getMetadata().containsKey("pagina"));
            assertTrue(documento.getMetadata().containsKey("documentoId"));
            if (documento.getText().contains("30 dias corridos")) {
                encontrouPrazo = true;
                assertTrue(((Number) documento.getMetadata().get("pagina")).intValue() == 1);
            }
        }

        assertTrue(encontrouPrazo, "o chunk com o prazo deve estar no top-k");

        List<Document> filtrados = vectorStore.similaritySearch(SearchRequest.builder()
                .query("reembolso")
                .topK(5)
                .similarityThreshold(0.0)
                .filterExpression(new FilterExpressionBuilder()
                        .eq("documentoId", id.toString())
                        .build())
                .build());

        assertFalse(filtrados.isEmpty());
        for (Document documento : filtrados) {
            assertTrue(id.toString().equals(documento.getMetadata().get("documentoId")));
        }
    }

    @Test
    void filtroPorDocumentoInexistenteRetornaVazio() {
        List<Document> resultados = vectorStore.similaritySearch(SearchRequest.builder()
                .query("troca")
                .topK(5)
                .similarityThreshold(0.0)
                .filterExpression(new FilterExpressionBuilder()
                        .eq("documentoId", UUID.randomUUID().toString())
                        .build())
                .build());

        assertTrue(resultados.isEmpty());
    }
}
