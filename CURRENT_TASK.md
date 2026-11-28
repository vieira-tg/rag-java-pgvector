# Tarefa atual

## Etapa 0 — governança e documentação base

- [x] Criar `AI_RULES.md`, `ARCHITECTURE.md`, `CONTEXT.md` e `CURRENT_TASK.md`.
- [x] Registrar versões verificadas e decisões iniciais.
- [x] Criar o esqueleto Maven e o wrapper.
- [x] Persistência: Flyway, entidade `Documento`, repositório e DTOs.
- [x] Ingestão: PDF, chunking, embeddings, idempotência e exclusão.
- [x] Consulta: busca, prompt, citações, SSE e tratamento de ausência de contexto.
- [x] Testes: unitários, integração com Testcontainers, modelos falsos e recall@k.
- [x] Infra: Dockerfile, Compose, Ollama loader, CI e README.
- [x] `./mvnw verify` com 15 testes.
- [x] Build da imagem Docker e `docker compose config`.
- [x] E2E containerizado de app + PostgreSQL/pgvector + ingestão + consulta, usando um servidor OpenAI-compatível falso.
- [ ] E2E completo com o serviço Ollama do Compose (bloqueado por instabilidade de armazenamento do Docker Desktop local).
- [x] Publicação no GitHub: <https://github.com/vieira-tg/rag-java-pgvector>.
- [x] CI verde: <https://github.com/vieira-tg/rag-java-pgvector/actions/runs/46198258120>.

## Definição de pronto

`docker compose up` sobe tudo; um PDF pode ser ingerido e consultado; `./mvnw verify` passa; o CI fica verde; o README está completo.
