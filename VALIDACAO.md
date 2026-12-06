# Validação e pendências

Documento operacional do estado do projeto. Ele complementa o `README.md`, o `ARCHITECTURE.md` e o `CURRENT_TASK.md`.

> **2026-12-06 — migração Windows → Linux concluída.** O projeto foi sincronizado para Ubuntu 26.04 e toda a validação foi refeita neste ambiente: `./mvnw verify`, build da imagem, `docker compose up` completo com Ollama, ingestão, consulta com citações, fallback, SSE, idempotência, exclusão e reinício. As seções históricas do Windows (28/11/2026) foram substituídas pelo registro atual; o que era específico daquele ambiente (cache Maven em `H:\`, junction, `docker_data.vhdx`, disco `C:` cheio) não se aplica mais e foi removido.

## Resumo

| Item | Status |
|---|---|
| Código, testes e documentação no repositório | Concluído |
| `./mvnw verify` no Linux | **15 testes, 0 falhas** (2026-12-06) |
| CI do GitHub Actions | **Verde** na validação anterior (sem novo push nesta rodada) |
| `docker compose config` | **Válido** |
| Imagem Docker multi-stage e usuário não-root | **Construída no Linux** |
| E2E app + PostgreSQL/pgvector + ingestão + consulta | **Executado** (2026-12-06) |
| E2E completo com Ollama do Compose | **Executado no Linux**, com adaptação local de modelo (ver "Limitação de memória da VM") |
| Operações de git finais | Commit local da sincronização Linux (sem push, a pedido) |

O repositório público está em <https://github.com/vieira-tg/rag-java-pgvector>.

## Ambiente Linux atual (2026-12-06)

| Componente | Valor verificado |
|---|---|
| Sistema | Ubuntu 26.04.1 LTS, kernel `7.0.0-44-generic`, x86_64 |
| Java | OpenJDK 21.0.13.1 (Ubuntu) em `/usr/lib/jvm/java-21-openjdk-amd64` |
| Maven | Wrapper 3.9.16 (`./mvnw`); **não** há `mvn` de sistema e ele não é necessário |
| Cache Maven local | `~/.m2/repository` (~918 MB) já populado na home Linux |
| Docker | 29.10.1, Compose v5.8.1, contexto `desktop-linux` ativo (`~/.docker/config.json` → `currentContext: desktop-linux`, socket `~/.docker/desktop/docker.sock`) |
| Usuário | No grupo `docker` — **nenhum comando `sudo` foi necessário** |
| Workspace | Disco **NTFS** (`ntfs3`, `/run/media/tiago/Disco Backup II/...`) mantido **por decisão explícita** do responsável (ver limitações abaixo) |
| Home Linux | NVMe/ext4 com ~1,6 TB livres (o disco NTFS está com 99% de uso, ~12 GB livres) |

### Limitações do workspace em NTFS (aceitas nesta rodada)

- Permissões Unix não persistem (`chmod` é ignorado): tudo aparece como `rwxr-xr-x`. O bit de execução do `mvnw` estava `100644` no git e foi corrigido no índice (`100755`); localmente o Git segue com `core.fileMode=false`, adequado para NTFS.
- O bind mount `./data/docs:/app/data/docs:ro` **chegava vazio ao container**: no Docker Desktop Linux, caminho em mídia NTFS fora da home não é compartilhado com o daemon, e o mount vazio mascarava os PDFs copiados na imagem — a ingestão inicial não encontrava nenhum documento (`GET /documentos` → `[]`, `/app/data/docs` vazio). **Correção aplicada no `docker-compose.yml`:** o bind mount foi removido; a imagem já contém os PDFs (`COPY data/docs` no `Dockerfile`). Para usar outros documentos, recrie a imagem com `docker compose build app`.
- Recomendação registrada (não executada, por decisão atual): mover o projeto para a home em ext4 eliminaria essas limitações, aceleraria o build em `target/` e daria espaço de sobra.

## Evidências da validação no Linux (2026-12-06)

### Build e testes

```text
./mvnw -B -ntp clean verify
Tests run: 15, Failures: 0, Errors: 0, Skipped: 0
BUILD SUCCESS
```

- Total de 23m20s,inflado pela carga paralela de outros builds/projetos nesta máquina (o `PerguntasIntegrationTest` sozinho levou 169,7 s porque cada classe sobe seu PostgreSQL via Testcontainers disputando CPU).
- Distribuição: `PerguntasIntegrationTest` 5, `RecallAtKIntegrationTest` 1, `DocumentoServiceTest` 3, `IngestaoIdempotenteIntegrationTest` 1, `IngestaoServiceTest` 3, `RecuperacaoIntegrationTest` 2.
- Sem Ollama e sem chave de API (modelos falsos + Testcontainers com `pgvector/pgvector:pg18`, baixada neste ambiente).

### Docker

- `docker compose config --quiet` passou; imagens resolvidas: `pgvector/pgvector:pg18`, `ollama/ollama:0.40.16`, `rag-java-pgvector-app`.
- `docker compose build app` concluiu com `BUILD SUCCESS` no estágio Maven (102 s) e gerou `rag-java-pgvector-app:latest`.
- Após a revisão do bind mount (acima), `docker compose up -d` subiu `postgres` e `ollama` **healthy**, `ollama-models` **Exited (0)** e o `app` healthy.
- Os 3 PDFs de `data/docs` foram ingeridos na subida a partir da imagem: 2 páginas e 2 chunks por documento (log `Documento ... ingerido` ×3).

### E2E completo com Ollama (com adaptação — ver abaixo)

Executado sobre as portas remapeadas do `.env` local (`APP_PORT=28081`, `POSTGRES_PORT=55432`, `OLLAMA_PORT=22134`):

- `GET /actuator/health` → `{"status":"UP"}` (HTTP 200).
- `GET /documentos` → 3 documentos `PROCESSADO`, `quantidadeChunks=2` em cada um.
- `POST /perguntas` ("Qual é o prazo para troca ou devolução?") → HTTP 200, `contextoEncontrado=true`, resposta menciona **30 dias**, `citacoes` com `politica-de-trocas.pdf` página 1 (similaridade 0,67) e página 2.
- Fallback com `limiarSimilaridade=1.0` → `contextoEncontrado=false`, `citacoes=[]`, mensagem fixa de ausência de informação (sem chamada ao chat).
- Filtro por `documentoId` → todas as citações do mesmo documento; `documentoId` inexistente (zeros) → HTTP 404 estruturado.
- Idempotência: reenviar `politica-de-trocas.pdf` → HTTP 200, `duplicado=true`, `chunksGravados=0`, sem novos vetores.
- Exclusão: `DELETE /documentos/{id}` (FAQ) → HTTP 204; documentos 3→2 e vetores 6→4; reenvio do mesmo PDF → HTTP 201 `PROCESSADO` com 2 chunks e vetores de volta a 6.
- SSE `POST /perguntas/stream` → eventos `citacoes` (1), `token` (80) e `fim` (1) com `contextoEncontrado=true`, nessa ordem.
- Banco: `vector_store` com 6 linhas (= soma dos chunks), coluna `embedding vector(768)` e índice `idx_vector_store_embedding_hnsw` (`hnsw`, `vector_cosine_ops`, `m=16`, `ef_construction=64`).
- Reinício: `docker compose restart app` → health UP, mesmos 3 documentos e 6 vetores, nenhum preso em `PROCESSANDO` (a ingestão inicial é idempotente por hash).

## Limitação de memória da VM do Docker Desktop

O E2E foi concluído com uma **adaptação local, registrada aqui**:

- O Docker Desktop Linux limita a VM a **~7,3 GB de RAM compartilhados por todos os containers** — nesta máquina havia **32 containers de outros projetos** em execução ao mesmo tempo.
- O modelo padrão de chat `qwen3.5:2b` (2,7 GB; buffer de ~1,9 GB ao carregar) foi **baixado com sucesso**, mas o carregamento foi repetidamente encerrado pelo kernel da VM: `llama-server process has terminated: signal: killed` (HTTP 500 do Ollama, inclusive no warm-up direto via `/api/chat`). O modelo de embeddings `embeddinggemma:300m` (621 MB) carregava normalmente.
- Solução local adotada **somente no `.env` (ignorado pelo Git)**: `OLLAMA_CHAT_MODEL=qwen2.5:1.5b` (986 MB) e `OLLAMA_NUM_CTX=2048`. Com isso o warm-up respondeu em ~3 s e todo o roteiro acima passou.
- Os defaults do repositório **não mudaram**: `.env.example` e o Compose seguem com `qwen3.5:2b`. A pendência abaixo é comprovar o modelo padrão em ambiente com a VM menos pressionada (máquina dedicada, VM do Docker Desktop com mais RAM ou menos projetos paralelos).

## O que ficou pendente

### 1. E2E com o modelo de chat padrão (`qwen3.5:2b`)

Repetir apenas a subida e a pergunta síncrona/SSE com o `.env` padrão (apagar `OLLAMA_CHAT_MODEL`/`OLLAMA_NUM_CTX` locais ou voltar aos valores do `.env.example`) em um momento sem outros projetos disputando a VM de 7,3 GB. Nada indica problema no projeto: a imagem, os modelos e o pipeline foram validados; o bloqueio é de memória do ambiente compartilhado.

### 2. Mover o projeto do NTFS para ext4 (recomendado, decisão adiada)

A rodada atual manteve o workspace em NTFS por escolha. Quando for conveniente, copiar o repositório para a home em ext4/NVMe (1,6 TB livres) remove as limitações de permissões, bind mount e espaço (o disco NTFS está com 99% de uso).

### 3. CI na branch atual

O último CI verde é o da validação anterior (<https://github.com/vieira-tg/rag-java-pgvector/actions/runs/46198381966>). Nesta rodada houve commit local **sem push** (a pedido); o workflow (`.github/workflows/ci.yml`, `ubuntu-latest`, Java 21, `chmod +x mvnw`) permanece válido e deve ser reexecutado após o push.

## Roteiro de aceite manual (ambiente Linux atual)

### Preparação

1. Garanta o Docker saudável (`docker info`, contexto `desktop-linux`) e espaço nos volumes (a home/NVMe tem 1,6 TB livres; os volumes do projeto ficam nela via Docker).
2. Verifique portas livres — **nesta máquina `8080`, `5432`, `11434`, `18081` e `21434` estavam ocupadas por outros projetos**; remapeie no `.env` as que estiverem em uso:

   ```bash
   ss -tlnp | grep -E ':(28081|55432|22134)\b'
   ```

3. Crie/ajuste o `.env` (a partir de `.env.example`):

   ```dotenv
   SPRING_PROFILES_ACTIVE=ollama
   POSTGRES_DB=rag
   POSTGRES_USER=rag
   POSTGRES_PASSWORD=rag
   APP_PORT=28081
   POSTGRES_PORT=55432
   OLLAMA_PORT=22134
   OLLAMA_CHAT_MODEL=qwen3.5:2b
   OLLAMA_EMBEDDING_MODEL=embeddinggemma:300m
   RAG_INGESTAO_INICIAL=true
   RAG_INGESTAO_TIMEOUT=10m
   RAG_CHUNK_SIZE=300
   RAG_CHUNK_OVERLAP=60
   RAG_TOP_K=5
   RAG_SIMILARIDADE_MINIMA=0.55
   RAG_EMBEDDING_DIMENSIONS=768
   ```

   > Nesta máquina, com a VM do Docker Desktop pressionada por outros projetos, foi necessário o modelo local reduzido descrito em "Limitação de memória da VM" (`OLLAMA_CHAT_MODEL=qwen2.5:1.5b`, `OLLAMA_NUM_CTX=2048`).

### Subida

```bash
docker compose config
docker compose build app
docker compose up -d
docker compose ps
docker compose logs -f ollama-models
docker compose logs -f app
curl -s http://localhost:28081/actuator/health
```

Critérios:

- [x] `postgres`, `ollama` e `app` estão `healthy`.
- [x] `ollama-models` terminou com sucesso (`Exited (0)`).
- [x] O log mostra os 3 PDFs indexados.
- [x] `GET /documentos` mostra 3 documentos `PROCESSADO`.
- [x] `quantidadeChunks` é maior que zero em cada documento.

### Consulta

```bash
curl -s -X POST http://localhost:28081/perguntas \
  -H "Content-Type: application/json" \
  -d '{
    "pergunta": "Qual é o prazo para troca ou devolução?",
    "topK": 5,
    "limiarSimilaridade": 0.55
  }'
```

Critérios:

- [x] `contextoEncontrado=true`.
- [x] A resposta menciona 30 dias.
- [x] `citacoes` contém `politica-de-trocas.pdf`, página 1.
- [x] Cada citação tem `documentoId`, `arquivo`, `pagina`, `similaridade` e `trecho`.

### Fallback sem contexto

```bash
curl -s -X POST http://localhost:28081/perguntas \
  -H "Content-Type: application/json" \
  -d '{"pergunta":"Qual a cor do unicórnio quântico?","topK":5,"limiarSimilaridade":1.0}'
```

Critérios:

- [x] `contextoEncontrado=false`.
- [x] `citacoes=[]`.
- [x] A resposta é a mensagem fixa de ausência de informação.

### Filtro por documento

Pegue um `id` em `GET /documentos` e envie:

```bash
curl -s -X POST http://localhost:28081/perguntas \
  -H "Content-Type: application/json" \
  -d '{"pergunta":"Como pedir reembolso?","documentoId":"COLE-O-ID","topK":3,"limiarSimilaridade":0.0}'
```

Critérios:

- [x] Todas as citações têm o mesmo `documentoId`.
- [x] Um `documentoId` inexistente retorna `404`.

### Idempotência

```bash
curl -s -X POST http://localhost:28081/documentos \
  -F "arquivo=@data/docs/politica-de-trocas.pdf"
```

Execute duas vezes (na validação, reenviar após a ingestão inicial). Critérios:

- [x] Reenvio: `200`, `duplicado=true`, `chunksGravados=0`.
- [x] `SELECT count(*) FROM vector_store` não aumentou no reenvio.

### Ingestão e exclusão

```bash
# Exclua um dos documentos já indexados e reinjere o mesmo arquivo
curl -i -X DELETE http://localhost:28081/documentos/COLE-O-ID
curl -s -X POST http://localhost:28081/documentos \
  -F "arquivo=@data/docs/faq-entrega-e-garantia.pdf"
```

Critérios:

- [x] O `DELETE` retorna `204` e os vetores do documento somem de `vector_store` (6→4).
- [x] A reinjeção retorna `201`, `PROCESSADO`, e os vetores voltam (4→6).

### SSE

```bash
curl -N -X POST http://localhost:28081/perguntas/stream \
  -H "Content-Type: application/json" \
  -d '{"pergunta":"Qual é a garantia do fone Aurora X?","topK":5,"limiarSimilaridade":0.0}'
```

Critérios:

- [x] Evento `citacoes` antes do texto.
- [x] Eventos `token` gerados pelo Ollama (80 observados).
- [x] Evento `fim` ao final.

### Banco e índice

```bash
docker compose exec postgres psql -U rag -d rag -c "\d+ vector_store"
docker compose exec postgres psql -U rag -d rag -c "SELECT count(*) FROM vector_store;"
docker compose exec postgres psql -U rag -d rag -c "SELECT indexdef FROM pg_indexes WHERE tablename = 'vector_store';"
```

Critérios:

- [x] Coluna `embedding` é `vector(768)`.
- [x] Índice HNSW com `vector_cosine_ops` existe.
- [x] `count(*)` é igual à soma de `quantidadeChunks` dos documentos `PROCESSADO`.

### Reinício idempotente

```bash
docker compose restart app
curl -s http://localhost:28081/documentos
```

Critérios:

- [x] A ingestão inicial roda novamente.
- [x] Os mesmos PDFs não duplicam documentos nem chunks.
- [x] Nenhum documento fica preso em `PROCESSANDO`.

### Logs

```bash
docker compose logs app
docker compose logs ollama
docker compose logs postgres
```

Critérios:

- [x] Sem stack traces de erro em operação normal (o único `ERROR` observado foi `Broken pipe` do teste SSE truncado manualmente com `head`; a captura completa do stream não apresenta erro).
- [x] Sem chave de API nos logs.
- [x] Sem conteúdo integral de PDFs nos logs.

## Checklist final

- [x] `./mvnw verify` local no Linux (15 testes).
- [x] `docker compose up` sobe tudo sem passo manual (com a adaptação local de modelo registrada).
- [x] Modelos Ollama baixados pelo `ollama-models` (incluindo o padrão `qwen3.5:2b`; uso local com `qwen2.5:1.5b` por limitação de RAM da VM).
- [x] 3 PDFs indexados.
- [x] Pergunta com citação de página.
- [x] Fallback sem LLM.
- [x] Idempotência.
- [x] Exclusão de documento e vetores.
- [x] SSE com tokens.
- [x] Índice HNSW.
- [x] README revisado para o Linux.

Restam apenas as pendências de ambiente registradas acima (comprovar o `qwen3.5:2b` padrão sem pressão de VM, mover o projeto do NTFS para ext4 quando conveniente e reexecutar o CI após o push). O encerramento da stack preserva os volumes: volte com `docker compose up -d` ou limpe tudo com `docker compose down -v`.

## Operações de git desta rodada

```bash
git status
git diff --check
git add VALIDACAO.md CONTEXT.md CURRENT_TASK.md README.md \
        docker-compose.yml .env.example mvnw
git commit -m "chore: sincroniza ambiente para Linux Ubuntu e valida E2E com Ollama"
# sem push nesta rodada (a pedido)
```

O `.env` local (portas e modelo reduzido) é ignorado pelo Git (`.gitignore`) e não entra no commit. O `mvnw` entra apenas com o modo executável (`100755`), sem mudança de conteúdo.
