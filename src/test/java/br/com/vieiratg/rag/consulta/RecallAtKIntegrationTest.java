package br.com.vieiratg.rag.consulta;

import static org.junit.jupiter.api.Assertions.assertTrue;

import br.com.vieiratg.rag.testsuporte.IntegracaoBase;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.ClassPathResource;

/**
 * Avaliação simples de recuperação: recall@k sobre perguntas com trecho esperado.
 *
 * <p>Usa o embedding lexical determinístico dos testes. O objetivo é detectar
 * regressões no pipeline, não medir a qualidade semântica do modelo real.</p>
 */
class RecallAtKIntegrationTest extends IntegracaoBase {

    @Autowired
    private VectorStore vectorStore;

    @Test
    void recallAtKMinimoParaConjuntoDeAvaliacao() throws Exception {
        ingerirEObterId("politica-de-trocas.pdf", lerPdf("politica-de-trocas.pdf"), 201);
        ingerirEObterId("manual-fone-aurora-x.pdf", lerPdf("manual-fone-aurora-x.pdf"), 201);
        ingerirEObterId("faq-entrega-e-garantia.pdf", lerPdf("faq-entrega-e-garantia.pdf"), 201);

        String json = new String(
                new ClassPathResource("avaliacao/recall.json").getInputStream().readAllBytes(),
                StandardCharsets.UTF_8);
        List<Map<String, Object>> casos = JsonPath.read(json, "$[*]");

        assertTrue(casos.size() >= 5);
        int acertos = 0;

        for (Map<String, Object> caso : casos) {
            String pergunta = (String) caso.get("pergunta");
            String trechoEsperado = (String) caso.get("trechoEsperado");
            String arquivoEsperado = (String) caso.get("arquivoEsperado");
            int topK = ((Number) caso.get("topK")).intValue();

            List<Document> recuperados = vectorStore.similaritySearch(SearchRequest.builder()
                    .query(pergunta)
                    .topK(topK)
                    .similarityThreshold(0.0)
                    .build());

            boolean encontrou = false;
            for (Document documento : recuperados) {
                String texto = documento.getText();
                String arquivo = String.valueOf(documento.getMetadata().get("arquivo"));
                if (texto.contains(trechoEsperado) && arquivo.equals(arquivoEsperado)) {
                    encontrou = true;
                    break;
                }
            }

            if (encontrou) {
                acertos++;
            }
        }

        double recall = (double) acertos / casos.size();
        assertTrue(recall >= 0.9,
                "recall@k abaixo do esperado: " + recall + " (" + acertos + "/" + casos.size() + ")");
    }
}
