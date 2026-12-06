# Tarefa atual

## Implementação

- [x] Criar `AI_RULES.md`, `ARCHITECTURE.md`, `CONTEXT.md` e `CURRENT_TASK.md`.
- [x] Registrar versões verificadas e decisões iniciais.
- [x] Criar o esqueleto Maven e o wrapper.
- [x] Persistência: Flyway, entidade `Documento`, repositório e DTOs.
- [x] Ingestão: PDF, chunking, embeddings, idempotência e exclusão.
- [x] Consulta: busca, prompt, citações, SSE e tratamento de ausência de contexto.
- [x] Testes: unitários, integração com Testcontainers, modelos falsos e recall@k.
- [x] Infra: Dockerfile, Compose, Ollama loader, CI e README.
- [x] Recuperação de ingestão `PROCESSANDO` órfã por timeout configurável.

## Validação

- [x] `./mvnw verify` com 15 testes.
- [x] Build da imagem Docker e `docker compose config`.
- [x] E2E containerizado de app + PostgreSQL/pgvector + ingestão + consulta, usando um servidor OpenAI-compatível falso.
- [x] E2E completo com o serviço Ollama do Compose no Linux (2026-12-06; com modelo de chat local reduzido por limitação de RAM da VM compartilhada — ver `VALIDACAO.md`).
- [x] Sincronização Windows → Linux Ubuntu 26.04: ambiente de teste refeito, portas remapeadas no `.env`, bind mount de `data/docs` removido (chegava vazio via NTFS) e modo executável do `mvnw` corrigido no git.
- [x] Publicação no GitHub: <https://github.com/vieira-tg/rag-java-pgvector>.
- [x] CI verde: <https://github.com/vieira-tg/rag-java-pgvector/actions/runs/46198381966>.
- [x] Roteiro completo de aceite manual e registro do ambiente em [VALIDACAO.md](VALIDACAO.md).

## Pendências

- [ ] Revalidar o E2E com o modelo de chat padrão `qwen3.5:2b` em ambiente sem pressão de RAM na VM do Docker Desktop (ver `VALIDACAO.md`).
- [ ] Considerar mover o projeto do disco NTFS (99% cheio) para a home em ext4/NVMe — decisão atual: ficar na NTFS.
- [ ] Fazer push da sincronização Linux e confirmar o CI verde na branch (commit local já feito, sem push a pedido).

## Definição de pronto

`docker compose up` sobe tudo; um PDF pode ser ingerido e consultado; `./mvnw verify` passa; o CI fica verde; o README está completo.

O roteiro detalhado, as evidências e as pendências de ambiente estão em [VALIDACAO.md](VALIDACAO.md).
