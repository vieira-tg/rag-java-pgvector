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
- `./mvnw verify` passou com 15 testes — refeito no Linux em 2026-12-06 (Ubuntu 26.04, Java 21.0.13.1, Maven Wrapper 3.9.16).
- Imagem Docker construída e `docker compose config` validado também no Linux.
- E2E containerizado (app + PostgreSQL/pgvector + ingestão + consulta) validado com um servidor OpenAI-compatível falso (Windows, 2026-11-28).
- **E2E completo com Ollama executado no Linux em 2026-12-06**: 3 PDFs indexados na subida, pergunta com citação de página, fallback sem contexto, filtro por documento, idempotência, exclusão/reingestão, SSE com tokens e índice HNSW — detalhes e evidências em `VALIDACAO.md`.
- O projeto foi **sincronizado do Windows para o Linux Ubuntu 26.04** mantendo o workspace em disco NTFS (decisão explícita); nenhuma permissão `sudo` foi necessária (Docker pelo contexto `desktop-linux`, usuário no grupo `docker`).
- Com a VM do Docker Desktop (7,3 GB) disputada por outros projetos, o modelo de chat padrão `qwen3.5:2b` não pôde ser carregado (OOM); o E2E usou localmente `qwen2.5:1.5b` via `.env` (ver `VALIDACAO.md`). Os defaults do repositório não mudaram.
- O roteiro de aceite manual, as evidências e as pendências operacionais estão em `VALIDACAO.md`.

## Versões verificadas em 2026-11-28

- Spring Boot 4.2.0
- Spring AI 2.1.0
- springdoc-openapi 3.2.1
- Testcontainers 2.0.5 (BOM do Boot)
- pgvector/pgvector:pg18
- Ollama `qwen3.5:2b` e `embeddinggemma:300m` (768 dimensões)

## Ambiente Linux verificado em 2026-12-06

- Ubuntu 26.04.1 LTS, kernel 7.0, Java OpenJDK 21.0.13.1, Maven Wrapper 3.9.16 (`mvn` de sistema ausente e desnecessário).
- Docker 29.10.1 + Compose v5.8.1 pelo contexto `desktop-linux`; usuário no grupo `docker`, sem `sudo`.
- Workspace mantido em disco NTFS por decisão explícita — ver limitações (permissões, bind mount removido, disco 99% cheio) em `VALIDACAO.md`.
- Portas locais remapeadas no `.env` (ignorado): `APP_PORT=28081`, `POSTGRES_PORT=55432`, `OLLAMA_PORT=22134`.
- VM do Docker Desktop limitada a ~7,3 GB e disputada por outros projetos: E2E com `qwen2.5:1.5b` local; revalidar o padrão `qwen3.5:2b` em ambiente calmo.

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
