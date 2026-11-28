package com.exemplo.rag.consulta;

/**
 * Fonte usada para responder. É derivada dos chunks recuperados, não do texto
 * inventado pelo modelo.
 *
 * @param documentoId  id do documento de controle
 * @param arquivo      nome do PDF
 * @param pagina       página do chunk
 * @param similaridade score de similaridade de cosseno
 * @param trecho       prévia do chunk recuperado
 */
public record Citacao(
        String documentoId,
        String arquivo,
        int pagina,
        double similaridade,
        String trecho) {
}
