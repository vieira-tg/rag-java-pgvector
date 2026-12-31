package br.com.vieiratg.rag.documento;

import java.util.UUID;

public class DocumentoNaoEncontradoException extends RuntimeException {

    public DocumentoNaoEncontradoException(UUID id) {
        super("Documento não encontrado: " + id);
    }
}
