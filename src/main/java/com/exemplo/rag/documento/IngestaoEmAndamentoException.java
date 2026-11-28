package com.exemplo.rag.documento;

import java.util.UUID;

/**
 * Indica que já existe uma ingestão em andamento para o mesmo hash.
 */
public class IngestaoEmAndamentoException extends RuntimeException {

    private final UUID documentoId;

    public IngestaoEmAndamentoException(UUID documentoId) {
        super("Já existe uma ingestão em andamento para este arquivo.");
        this.documentoId = documentoId;
    }

    public UUID getDocumentoId() {
        return documentoId;
    }
}
