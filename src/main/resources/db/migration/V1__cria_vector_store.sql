-- Extensões exigidas pelo PgVectorStore e para geração de UUID.
CREATE EXTENSION IF NOT EXISTS vector;
CREATE EXTENSION IF NOT EXISTS hstore;
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- Tabela de vetores no formato esperado pelo Spring AI PgVectorStore.
-- A dimensão vem do placeholder configurado em application.yml.
CREATE TABLE vector_store (
    id uuid PRIMARY KEY DEFAULT uuid_generate_v4(),
    content text,
    metadata json,
    embedding vector(${embedding_dimensions})
);

-- Distância de cosseno, alinhada ao parâmetro distance-type=cosine_distance.
-- m e ef_construction são os valores usuais para corpora pequenos/médios.
CREATE INDEX idx_vector_store_embedding_hnsw
    ON vector_store
    USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64);
