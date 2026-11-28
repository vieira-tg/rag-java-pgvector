# Tarefa atual

## Etapa 0 — governança e documentação base

- [x] Criar `AI_RULES.md`, `ARCHITECTURE.md`, `CONTEXT.md` e `CURRENT_TASK.md`.
- [x] Registrar versões verificadas e decisões iniciais.
- [ ] Criar o esqueleto Maven e o wrapper.
- [ ] Validar o build inicial.

## Próximas etapas

1. Persistência: Flyway, entidade `Documento`, repositório e DTOs.
2. Ingestão: PDF, chunking, embeddings, idempotência e exclusão.
3. Consulta: busca, prompt, citações, SSE e tratamento de ausência de contexto.
4. Testes: unitários, integração com Testcontainers, modelos falsos e recall@k.
5. Infra: Dockerfile, Compose, Ollama loader, CI e README.
6. Revisão final: `mvn verify`, `docker compose config`, commits e publicação.

## Definição de pronto

`docker compose up` sobe tudo; um PDF pode ser ingerido e consultado; `./mvnw verify` passa; o CI fica verde; o README está completo.
