-- Controle de documentos e idempotência por hash do arquivo.
CREATE TABLE documentos (
    id uuid PRIMARY KEY,
    nome_arquivo varchar(255) NOT NULL,
    hash_sha256 varchar(64) NOT NULL,
    paginas integer NOT NULL DEFAULT 0,
    quantidade_chunks integer NOT NULL DEFAULT 0,
    status varchar(20) NOT NULL,
    mensagem_erro text,
    criado_em timestamptz NOT NULL,
    atualizado_em timestamptz NOT NULL,
    CONSTRAINT uk_documentos_hash_sha256 UNIQUE (hash_sha256),
    CONSTRAINT ck_documentos_status CHECK (status IN ('PROCESSANDO', 'PROCESSADO', 'FALHA'))
);

CREATE INDEX idx_documentos_criado_em ON documentos (criado_em DESC);
CREATE INDEX idx_documentos_status ON documentos (status);
