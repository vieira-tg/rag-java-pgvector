# Contexto do projeto

## O que é

`rag-java-pgvector` é um projeto de portfólio que implementa um pipeline RAG completo em Java 21:

- ingestão de PDFs com metadados por página;
- chunks com tamanho e sobreposição configuráveis;
- embeddings e busca vetorial no PostgreSQL com pgvector;
- respostas com citações de arquivo e página;
- resposta segura quando não há contexto relevante;
- Ollama local por padrão e OpenAI opcional;
- Docker Compose e CI.

O domínio é fictício: **Loja Aurora**, com políticas de trocas, manual de um fone e FAQ de entrega/garantia. Nenhum dado real de empresa ou cliente é usado.

## Estado atual

- Repositório local com remote `https://github.com/vieira-tg/rag-java-pgvector`.
- Documentos de governança criados antes do código.
- Build, persistência, ingestão, consulta, SSE, testes, Docker/Compose, CI e README implementados.
- `./mvnw verify` passou com 15 testes.
- Imagem Docker construída e `docker compose config` validado.
- E2E containerizado (app + PostgreSQL/pgvector + ingestão + consulta) validado com um servidor OpenAI-compatível falso.
- O E2E completo com Ollama não foi concluído neste ambiente por instabilidade do armazenamento do Docker Desktop após o disco ficar cheio.

## Versões verificadas em 2026-11-28

- Spring Boot 4.2.0
- Spring AI 2.1.0
- springdoc-openapi 3.2.1
- Testcontainers 2.0.5 (BOM do Boot)
- pgvector/pgvector:pg18
- Ollama `qwen3.5:2b` e `embeddinggemma:300m` (768 dimensões)

## Restrições

- Sem chave de API no caminho padrão.
- Sem Ollama no CI: testes usam modelos falsos e Testcontainers.
- Versões e APIs devem ser confirmadas na documentação/jars oficiais, não presumidas.
- Conteúdo de PDF e pergunta do usuário são não confiáveis.

## Convenções

- Pacote base: `com.exemplo.rag`.
- DTOs são `record`s; entidades JPA nunca são serializadas.
- Lógica de negócio usa `for` explícito e comentários inline em português.
- Commits pequenos, em português.
