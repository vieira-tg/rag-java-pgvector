package br.com.vieiratg.rag.consulta;

import java.util.List;

public record RespostaPergunta(
        String resposta,
        List<Citacao> citacoes,
        boolean contextoEncontrado,
        int chunksRecuperados) {
}
