package com.exemplo.rag.documento;

import java.util.UUID;

/**
 * Documento de controle não encontrado.
 */
public class DocumentoNaoEncontradoException extends RuntimeException {

    public DocumentoNaoEncontradoException(UUID id) {
        super("Documento não encontrado: " + id);
    }
}
