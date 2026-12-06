# RAG Java + pgvector

[![CI](https://github.com/vieira-tg/rag-java-pgvector/actions/workflows/ci.yml/badge.svg)](https://github.com/vieira-tg/rag-java-pgvector/actions/workflows/ci.yml)
![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2.0-6DB33F)
![Spring AI](https://img.shields.io/badge/Spring_AI-2.1.0-6DB33F)
![pgvector](https://img.shields.io/badge/PostgreSQL-pgvector-336791)
![License](https://img.shields.io/badge/license-MIT-blue)

## English summary

A complete, portfolio-grade **Retrieval-Augmented Generation (RAG)** application in Java 21. It ingests PDFs page by page, stores chunks and embeddings in **PostgreSQL + pgvector**, retrieves the most relevant chunks, and answers questions with **file/page citations**. The default provider is **Ollama** (no API key required); an optional OpenAI profile is included. The project ships with Docker Compose, Testcontainers integration tests, a fake-model CI path, and a small recall@k evaluation.

The business domain is fictional: **Loja Aurora**, an invented store. No customer or company data is used.

---

## Visão geral

Este repositório demonstra um pipeline RAG completo, do PDF à resposta citada:

- upload de PDF por multipart e ingestão automática de `data/docs` na subida;
- leitura **página a página** com `PagePdfDocumentReader`;
- chunking por tokens com tamanho e sobreposição configuráveis;
- metadados de arquivo, página, hash, data e índice do chunk;
- embeddings e busca vetorial no PostgreSQL com **pgvector**;
- respostas com citações derivadas dos chunks recuperados;
- resposta segura de "não sei" quando nada relevante é encontrado;
- idempotência por SHA-256 e exclusão de documento com seus vetores;
- Ollama local por padrão e OpenAI opcional;
- streaming SSE opcional;
- Docker Compose, CI, testes com Testcontainers e avaliação recall@k.

O domínio de exemplo é fictício: uma política de trocas, um manual de fone e um FAQ de entrega/garantia da **Loja Aurora**.

## Stack e versões

Versões verificadas em **2026-11-28**, consultando documentação, Maven Central e imagens Docker:

| Componente | Versão |
|---|---|
| Java | 21 (LTS) |
| Spring Boot | 4.2.0 |
| Spring AI | 2.1.0 |
| Spring Data JPA / Hibernate | gerenciados pelo Boot 4.2 |
| Flyway | 12.11.0 (gerenciado pelo Boot) |
| springdoc-openapi | 3.2.1 |
| PostgreSQL + pgvector | `pgvector/pgvector:pg18` |
| Testcontainers | 2.0.5 (BOM do Boot) |
| Ollama | `ollama/ollama:0.40.16` |
| Chat padrão | `qwen3.5:2b` |
| Embeddings padrão | `embeddinggemma:300m` (768 dimensões) |

O Spring AI 2.1 é construído sobre o Spring Boot 4.2. O projeto usa os starters `spring-ai-starter-model-ollama`, `spring-ai-starter-model-openai`, `spring-ai-starter-vector-store-pgvector` e o leitor `spring-ai-pdf-document-reader`.

## Arquitetura

```mermaid
flowchart TB
    API["Controllers REST<br/>/documentos e /perguntas"]
    ING["IngestaoService"]
    CON["ConsultaService"]
    PDF["PagePdfDocumentReader<br/>1 página por Document"]
    SPLIT["TokenTextSplitter<br/>chunk + overlap"]
    EMB["EmbeddingModel<br/>Ollama ou OpenAI"]
    CHAT["ChatModel<br/>Ollama ou OpenAI"]
    JPA[("documentos<br/>controle JPA")]
    VEC[("vector_store<br/>pgvector + HNSW")]

    API --> ING
    API --> CON
    ING --> PDF --> SPLIT --> EMB --> VEC
    ING --> JPA
    CON --> VEC
    CON --> CHAT
```

### Fluxo de ingestão

```mermaid
flowchart LR
    A["POST /documentos<br/>multipart PDF"] --> B["Valida assinatura e nome"]
    B --> C["Calcula SHA-256"]
    C --> D{"Hash já processado?"}
    D -- "sim" --> E["Resposta 200<br/>duplicado=true"]
    D -- "não" --> F["Registra PROCESSANDO"]
    F --> G["Lê páginas com PDFBox"]
    G --> H["Divide cada página<br/>300 tokens, overlap 60"]
    H --> I["Adiciona metadados<br/>arquivo, página, hash, data"]
    I --> J["Gera embeddings"]
    J --> K[("vector_store<br/>HNSW cosseno")]
    K --> L["Marca PROCESSADO"]
```

Na subida, a flag `RAG_INGESTAO_INICIAL=true` percorre `data/docs` e executa o mesmo fluxo. O Compose liga a flag por padrão.

### Fluxo de consulta

```mermaid
flowchart LR
    A["POST /perguntas"] --> B["Embedding da pergunta"]
    B --> C["Busca top-k<br/>limiar + filtro opcional"]
    C --> D{"Encontrou chunks?"}
    D -- "não" --> E["Resposta fixa<br/>sem chamar o LLM"]
    D -- "sim" --> F["Prompt com contexto delimitado<br/>e nonce por requisição"]
    F --> G["ChatModel"]
    G --> H["Resposta"]
    C --> I["Citações montadas<br/>a partir dos metadados"]
    H --> J["Resposta + citações"]
    I --> J
```

## Decisões de projeto

### Leitor de PDF: `PagePdfDocumentReader`, não Tika

O `PagePdfDocumentReader` usa PDFBox e produz um `Document` por página, preservando `page_number`. Isso permite citar **arquivo e página** com precisão e impede que um chunk comece em uma página e termine em outra.

O `TikaDocumentReader` é mais genérico (DOCX, PPTX, HTML), mas não oferece uma segmentação de página confiável. Neste projeto, o escopo é PDF e a citação por página é um requisito, então o leitor de páginas é a escolha correta.

### Chunking

- **300 tokens por chunk** e **60 tokens de sobreposição** por padrão.
- O `TokenTextSplitter` conta tokens, não caracteres.
- A sobreposição preserva frases que caem na fronteira entre chunks.
- Cada página é dividida separadamente para manter a citação correta.
- Espaços visuais extraídos do PDF são normalizados para não poluir o embedding nem o prompt.

Esses valores são ponto de partida para um corpus pequeno. Ajuste `RAG_CHUNK_SIZE` e `RAG_CHUNK_OVERLAP` conforme o modelo e o tamanho dos documentos.

### Top-k e limiar

- **top-k 5** e **limiar de cosseno 0,55** por padrão.
- A busca usa similaridade de cosseno do pgvector.
- O limiar evita enviar chunks pouco relacionados ao modelo.
- Se nenhum chunk passar do limiar, a API não chama o LLM e devolve uma mensagem fixa de ausência de informação.

Valores muito baixos aumentam recall e ruído; valores muito altos podem eliminar a resposta correta. O endpoint permite sobrescrever `topK` e `limiarSimilaridade` por requisição, respeitando os limites configurados.

### HNSW com cosseno

A migração Flyway cria:

```sql
CREATE INDEX idx_vector_store_embedding_hnsw
    ON vector_store
    USING hnsw (embedding vector_cosine_ops)
    WITH (m = 16, ef_construction = 64);
```

HNSW oferece boa relação recall/latência e não exige treinamento prévio como IVF-Flat. `m=16` e `ef_construction=64` são valores usuais para começar. O índice é aproximado: aumente `ef_construction` ou ajuste `hnsw.ef_search` se recall for mais importante que latência.

### Dimensão e troca de modelo de embedding

A tabela usa `vector(768)`, dimensão do `embeddinggemma:300m`. O perfil OpenAI usa `text-embedding-3-small` com `dimensions=768` para compartilhar a mesma tabela.

**Trocar o modelo ou a dimensão exige recriar a tabela e reingerir todos os documentos.** O Flyway não altera uma migração já aplicada. O caminho mais simples em desenvolvimento é:

```bash
docker compose down -v
docker compose up --build
```

Em produção, crie uma nova tabela/índice, reindexe e faça a troca de forma coordenada. Nunca misture vetores de modelos diferentes na mesma coluna.

### Idempotência

O SHA-256 do arquivo é a chave de idempotência. Reenviar o mesmo PDF:

- devolve o registro existente com `duplicado=true`;
- não chama embeddings;
- não cria novos chunks.

Se uma tentativa anterior falhou, o mesmo id é reutilizado e os vetores parciais são removidos antes da nova tentativa. Uploads simultâneos do mesmo hash são resolvidos no banco com `INSERT ... ON CONFLICT`, e o segundo recebe `409 Conflict` enquanto o primeiro processa. Um registro `PROCESSANDO` mais antigo que `RAG_INGESTAO_TIMEOUT` é tratado como órfão (por exemplo, após um crash) e pode ser retomado.

### Defesa contra prompt injection

O conteúdo do PDF é dado não confiável. O prompt:

- coloca o contexto em um bloco delimitado por uma tag com **nonce aleatório por requisição**;
- escapa `<`, `>` e `&` do conteúdo para impedir fechamento do bloco;
- instrui o modelo a ignorar ordens contidas nos documentos;
- separa a pergunta do usuário do bloco de contexto;
- exige citações no formato `[arquivo, p. N]`.

**Isso é mitigação, não garantia.** Um PDF pode conter instruções maliciosas, e modelos pequenos são especialmente suscetíveis. A lista `citacoes` devolvida pela API é confiável porque vem dos metadados da recuperação; o texto da resposta pode conter uma citação inventada pelo modelo. Para produção, considere filtros de conteúdo, validação de saída, modelos maiores, allowlists de documentos e revisão humana em fluxos sensíveis.

## Como rodar

### Pré-requisitos

- Docker Engine/Desktop com Compose v2 (no Linux, o contexto `desktop-linux` do Docker Desktop funciona sem `sudo` se o usuário estiver no grupo `docker`);
- para desenvolvimento local sem container da aplicação: Java 21 e Maven Wrapper (já incluído — não é preciso instalar o Maven do sistema);
- cerca de 8 GB de RAM livres para a VM do Docker **sem outros projetos disputando memória**: com a VM pressionada, o modelo padrão `qwen3.5:2b` pode ser encerrado por falta de memória (foi o que ocorreu na validação Linux de 2026-12-06; ver [VALIDACAO.md](VALIDACAO.md));
- GPU NVIDIA é opcional (há bloco comentado no Compose).

### Subida completa

```bash
cp .env.example .env   # opcional; os defaults funcionam
docker compose up --build
```

O Compose:

1. sobe o PostgreSQL/pgvector e espera o healthcheck;
2. sobe o Ollama e espera o healthcheck;
3. executa o serviço `ollama-models`, que baixa `qwen3.5:2b` e `embeddinggemma:300m` e termina;
4. sobe a aplicação, que espera o banco e os modelos;
5. ingere automaticamente os PDFs de `data/docs` — eles já estão **dentro da imagem** (`COPY` no `Dockerfile`); o Compose não usa bind mount para essa pasta porque, no Linux com o projeto em disco NTFS fora da home, o Docker Desktop não compartilha o caminho e o mount chegava vazio. Para testar outros documentos, recrie a imagem (`docker compose build app`) ou use `POST /documentos`.

Se `8080`, `5432` ou `11434` estiverem ocupadas por outros projetos, remapeie `APP_PORT`, `POSTGRES_PORT` e `OLLAMA_PORT` no `.env` (na validação Linux foram usados `28081`, `55432` e `22134`).

A primeira execução baixa os modelos e pode demorar. Acompanhe:

```bash
docker compose ps
docker compose logs -f ollama-models
docker compose logs -f app
curl http://localhost:8080/actuator/health
```

Swagger UI: <http://localhost:8080/swagger-ui.html>  
OpenAPI JSON: <http://localhost:8080/v3/api-docs>

### Perguntar

```bash
curl -s -X POST http://localhost:8080/perguntas \
  -H "Content-Type: application/json" \
  -d '{
    "pergunta": "Qual é o prazo para troca ou devolução?",
    "topK": 5,
    "limiarSimilaridade": 0.55
  }'
```

Exemplo de resposta:

```json
{
  "resposta": "O prazo é de 30 dias corridos após o recebimento [politica-de-trocas.pdf, p. 1].",
  "citacoes": [
    {
      "documentoId": "2e9e...",
      "arquivo": "politica-de-trocas.pdf",
      "pagina": 1,
      "similaridade": 0.81,
      "trecho": "A Loja Aurora aceita troca ou devolução em até 30 dias corridos..."
    }
  ],
  "contextoEncontrado": true,
  "chunksRecuperados": 3
}
```

### Streaming SSE

```bash
curl -N -X POST http://localhost:8080/perguntas/stream \
  -H "Content-Type: application/json" \
  -d '{"pergunta":"Qual é a garantia do fone Aurora X?","topK":5}'
```

Eventos: `citacoes`, `token`, `fim` e, em falha do provedor, `erro`.

### Ingerir um PDF

```bash
curl -s -X POST http://localhost:8080/documentos \
  -F "arquivo=@data/docs/politica-de-trocas.pdf"
```

Resposta nova: HTTP `201`. Reenvio do mesmo arquivo: HTTP `200` com `"duplicado": true`.

### Listar, consultar e excluir

```bash
curl -s http://localhost:8080/documentos
curl -s http://localhost:8080/documentos/{id}
curl -s -X DELETE http://localhost:8080/documentos/{id} -o /dev/null -w "%{http_code}\n"
```

A exclusão remove o registro de controle e todos os chunks do documento na tabela `vector_store`.

### Perfil OpenAI opcional

O perfil OpenAI usa `gpt-5.4-mini` para chat e `text-embedding-3-small` com 768 dimensões para embeddings. A tabela é a mesma.

Com o PostgreSQL local do Compose:

```bash
docker compose up -d postgres

SPRING_PROFILES_ACTIVE=openai \
OPENAI_API_KEY="sua-chave" \
./mvnw spring-boot:run
```

Ou via Compose, lembrando que os serviços Ollama também sobem:

```bash
SPRING_PROFILES_ACTIVE=openai OPENAI_API_KEY="sua-chave" docker compose up --build
```

Nunca commite a chave. Use `.env` local (ignorado pelo Git) ou o gerenciador de segredos do seu ambiente.

## API

| Método | Caminho | Descrição |
|---|---|---|
| `POST` | `/documentos` | Upload multipart (`arquivo`) e indexação |
| `GET` | `/documentos` | Lista documentos de controle |
| `GET` | `/documentos/{id}` | Consulta um documento |
| `DELETE` | `/documentos/{id}` | Remove documento e chunks |
| `POST` | `/perguntas` | Pergunta síncrona com citações |
| `POST` | `/perguntas/stream` | Pergunta com streaming SSE |
| `GET` | `/actuator/health` | Healthcheck |
| `GET` | `/swagger-ui.html` | Documentação interativa |

Erros seguem o formato:

```json
{
  "timestamp": "2026-11-28T12:00:00Z",
  "status": 400,
  "erro": "Bad Request",
  "detalhe": "arquivo: ...",
  "caminho": "/documentos"
}
```

## Configuração

Variáveis principais (todas com defaults seguros para o Compose):

| Variável | Default | Descrição |
|---|---|---|
| `SPRING_PROFILES_ACTIVE` | `ollama` | `ollama` ou `openai` |
| `DB_URL` | `jdbc:postgresql://localhost:5432/rag` | JDBC |
| `DB_USERNAME` / `DB_PASSWORD` | `rag` / `rag` | credenciais |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | endpoint Ollama |
| `OLLAMA_CHAT_MODEL` | `qwen3.5:2b` | modelo de chat |
| `OLLAMA_EMBEDDING_MODEL` | `embeddinggemma:300m` | embeddings (768d) |
| `OPENAI_API_KEY` | vazio | obrigatória no perfil OpenAI |
| `OPENAI_CHAT_MODEL` | `gpt-5.4-mini` | chat OpenAI |
| `OPENAI_EMBEDDING_MODEL` | `text-embedding-3-small` | embeddings OpenAI |
| `RAG_EMBEDDING_DIMENSIONS` | `768` | dimensão da coluna vetorial |
| `RAG_INGESTAO_INICIAL` | `false` (Compose: `true`) | ingere `data/docs` na subida |
| `RAG_DOCS_DIR` | `data/docs` | diretório da ingestão inicial |
| `RAG_CHUNK_SIZE` | `300` | tokens por chunk |
| `RAG_CHUNK_OVERLAP` | `60` | tokens de sobreposição |
| `RAG_INGESTAO_TIMEOUT` | `10m` | tempo para considerar um `PROCESSANDO` órfão |
| `RAG_TOP_K` | `5` | chunks recuperados |
| `RAG_MAX_TOP_K` | `20` | teto de `topK` |
| `RAG_SIMILARIDADE_MINIMA` | `0.55` | limiar de cosseno |
| `RAG_MAX_UPLOAD` | `20MB` | tamanho máximo do PDF |

A configuração fica em `application.yml`, `application-openai.yml` e `application-test.yml`. Veja também `.env.example`.

## Testes e avaliação

```bash
./mvnw verify
```

Os testes de integração usam **Testcontainers** com a imagem `pgvector/pgvector:pg18` e **não dependem de Ollama**. A seleção de modelos fica em `none` e beans falsos entram no lugar:

- `FakeEmbeddingModel`: hashing lexical determinístico em 768 dimensões;
- `FakeChatModel`: captura o prompt e devolve uma resposta controlada.

Cobertura principal:

- `IngestaoServiceTest`: chunking por página, metadados, idempotência e PDF inválido;
- `IngestaoIdempotenteIntegrationTest`: mesmo hash não duplica chunks; `DELETE` remove vetores;
- `RecuperacaoIntegrationTest`: top-k, metadados e filtro por documento no pgvector real;
- `PerguntasIntegrationTest`: contexto recuperado entra no prompt, citações vêm dos metadados, fallback sem LLM e escape de conteúdo malicioso;
- `RecallAtKIntegrationTest`: recall@k sobre o conjunto em `src/test/resources/avaliacao/recall.json`.

A avaliação de recall usa o embedding lexical falso. Ela detecta regressões no pipeline e no índice, mas **não mede a qualidade semântica** do modelo real. Para uma avaliação semântica, troque o bean falso por Ollama/OpenAI e compare as respostas com um conjunto rotulado.

## Status de validação

- `./mvnw verify` no Linux (Ubuntu 26.04, 2026-12-06): 15 testes, 0 falhas.
- E2E completo com Ollama no Linux (2026-12-06): 3 PDFs indexados, pergunta com citação, fallback, SSE, idempotência, exclusão e índice HNSW verificados — com modelo de chat local reduzido (`qwen2.5:1.5b`) porque a VM compartilhada do Docker Desktop estourou a memória ao carregar o padrão `qwen3.5:2b`. Detalhes em [VALIDACAO.md](VALIDACAO.md).
- CI (validação anterior): <https://github.com/vieira-tg/rag-java-pgvector/actions/runs/46198381966>.
- Roteiro de aceite manual, evidências e pendências de ambiente: [VALIDACAO.md](VALIDACAO.md).

## Estrutura

```text
.
├── .github/workflows/ci.yml
├── data/docs/                  # PDFs fictícios da Loja Aurora
├── src/main/java/com/exemplo/rag
│   ├── comum/                  # erros padronizados
│   ├── config/                 # propriedades, OpenAPI
│   ├── consulta/               # busca, prompt, SSE e controller
│   └── documento/              # ingestão, JPA, DTOs e controller
├── src/main/resources
│   ├── db/migration/           # Flyway: vector_store e documentos
│   └── application*.yml
├── src/test/java               # unitários, Testcontainers e recall@k
├── docker-compose.yml
├── Dockerfile
├── AI_RULES.md
├── ARCHITECTURE.md
├── VALIDACAO.md
└── README.md
```

## Segurança e limitações

- **Sem autenticação/autorização.** A API é de portfólio; em produção, coloque-a atrás de autenticação e rate limiting.
- **PDFs com texto.** PDFs escaneados precisam de OCR, que não faz parte deste escopo.
- **Extração imperfeita.** Layouts complexos, tabelas e colunas podem gerar texto fora de ordem.
- **Citações.** A lista `citacoes` é fiel aos chunks recuperados; o texto gerado pode citar um formato errado. A instrução de citação reduz, mas não elimina, esse risco.
- **Prompt injection.** Delimitação, escape e instrução são mitigações; não há garantia contra conteúdo adversarial.
- **Modelo pequeno.** `qwen3.5:2b` é escolhido para rodar em CPU; respostas podem ser menos precisas que modelos maiores.
- **Ingestão síncrona.** PDFs grandes mantêm a requisição aberta. Para volume maior, use fila e processamento assíncrono.
- **Uma dimensão por tabela.** Não é possível misturar embeddings de modelos/dimensões diferentes.
- **HNSW é aproximado.** O índice pode perder vizinhos; avalie recall e ajuste os parâmetros.
- **Sem memória conversacional.** Cada pergunta é independente.
- **Sem multi-tenant.** Não há isolamento por organização/usuário.

## Solução de problemas

**A aplicação não sobe e o log aponta para Ollama**

Verifique `docker compose logs ollama ollama-models`. O serviço `ollama-models` precisa terminar com sucesso. Em máquinas lentas, aumente o `start_period` do healthcheck.

**Pouco contexto / resposta "não sei"**

Reduza `RAG_SIMILARIDADE_MINIMA` (por exemplo, `0.45`), aumente `RAG_TOP_K` ou confira se o PDF foi indexado em `GET /documentos`.

**Porta ocupada**

Ajuste `APP_PORT`, `POSTGRES_PORT` ou `OLLAMA_PORT` no `.env`.

**Quero começar do zero**

```bash
docker compose down -v
docker compose up --build
```

Isso apaga banco, modelos e índices. É necessário ao trocar a dimensão do embedding.

**GPU NVIDIA**

Descomente o bloco `deploy.resources.reservations.devices` no serviço `ollama` e garanta que o NVIDIA Container Toolkit está instalado. Sem GPU, o Ollama usa CPU.

## Próximos passos

- autenticação, autorização e rate limiting;
- ingestão assíncrona com fila e status consultável;
- OCR para PDFs escaneados;
- busca híbrida (BM25 + vetorial) e reranking;
- filtros por data, tipo de documento e outras dimensões de metadados;
- avaliação semântica com modelos reais e conjunto rotulado maior;
- observabilidade de latência, tokens e qualidade;
- suporte a múltiplas coleções e isolamento multi-tenant.

## Comparação com LangChain4j

As decisões e diferenças de abordagem entre Spring AI e LangChain4j estão no repositório complementar:  
<https://github.com/vieira-tg/spring-ai-vs-langchain4j>

## Licença

MIT. Veja [LICENSE](LICENSE).
