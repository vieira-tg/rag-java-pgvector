package com.exemplo.rag.testsuporte;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.ai.document.Document;
import org.springframework.ai.embedding.Embedding;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.ai.embedding.EmbeddingRequest;
import org.springframework.ai.embedding.EmbeddingResponse;

/**
 * Embedding determinístico para testes: hashing lexical com 768 dimensões.
 *
 * <p>Não substitui um modelo semântico. Serve para exercitar o pgvector, a
 * idempotência e o recall de forma reproduzível no CI, sem Ollama.</p>
 */
public class FakeEmbeddingModel implements EmbeddingModel {

    public static final int DIMENSOES = 768;

    private static final Set<String> STOPWORDS = Set.of(
            "a", "o", "as", "os", "ao", "aos", "de", "da", "do", "das", "dos",
            "e", "em", "na", "nas", "no", "nos", "por", "para", "com", "sem",
            "que", "qual", "quais", "quanto", "quantos", "como", "onde", "quando",
            "um", "uma", "uns", "umas", "se", "sobre", "tem", "ter", "foi", "sao",
            "loja", "aurora", "cliente", "produto");

    @Override
    public EmbeddingResponse call(EmbeddingRequest request) {
        List<Embedding> embeddings = new java.util.ArrayList<>();
        List<String> textos = request.getInstructions();

        for (int i = 0; i < textos.size(); i++) {
            embeddings.add(new Embedding(embedTexto(textos.get(i)), i));
        }
        return new EmbeddingResponse(embeddings);
    }

    @Override
    public float[] embed(Document document) {
        return embedTexto(document.getText());
    }

    @Override
    public float[] embed(String text) {
        return embedTexto(text);
    }

    @Override
    public int dimensions() {
        return DIMENSOES;
    }

    /**
     * Gera um vetor lexical normalizado. Palavras recebem peso 1 e plurais
     * simples são reduzidos para aumentar a sobreposição nos testes.
     */
    public float[] embedTexto(String texto) {
        float[] vetor = new float[DIMENSOES];
        if (texto == null || texto.isBlank()) {
            // Vetor não nulo evita NaN em similaridade de cosseno.
            vetor[0] = 1.0f;
            return vetor;
        }

        String normalizado = Normalizer.normalize(texto, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);

        String[] palavras = normalizado.split("[^a-z0-9]+");
        for (String palavra : palavras) {
            if (palavra.length() < 3 || STOPWORDS.contains(palavra)) {
                continue;
            }

            String termo = simplificarPlural(palavra);
            int indice = Math.floorMod(termo.hashCode(), DIMENSOES);
            vetor[indice] = vetor[indice] + 1.0f;
        }

        normalizar(vetor);
        return vetor;
    }

    private String simplificarPlural(String palavra) {
        if (palavra.length() > 4 && palavra.endsWith("s")) {
            return palavra.substring(0, palavra.length() - 1);
        }
        return palavra;
    }

    private void normalizar(float[] vetor) {
        double soma = 0.0;
        for (float valor : vetor) {
            soma += valor * valor;
        }

        if (soma == 0.0) {
            vetor[0] = 1.0f;
            return;
        }

        float norma = (float) Math.sqrt(soma);
        for (int i = 0; i < vetor.length; i++) {
            vetor[i] = vetor[i] / norma;
        }
    }
}
