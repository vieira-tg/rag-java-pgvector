package br.com.vieiratg.rag.consulta;

public record Citacao(
    String documentoId,
    String arquivo,
    int pagina,
    double similaridade,
    String trecho) {
}
