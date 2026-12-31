# RAG Java + pgvector

Aplicação de exemplo em **Java 21 / Spring Boot** que indexa PDFs no **PostgreSQL + pgvector** e responde perguntas em linguagem natural com base no conteúdo dos documentos, citando arquivo e página.

Tudo roda **localmente** com **Ollama** — não precisa de chave de API. O domínio é fictício: a **Loja Aurora** (política de trocas, manual de um fone e FAQ de entrega/garantia).

## Stack

- Java 21, Spring Boot 4.2, Spring AI 2.1
- PostgreSQL 18 + pgvector (Flyway para migrações)
- Ollama local (`qwen3.5:2b` para chat e `embeddinggemma:300m` para embeddings, 768 dimensões)
- Docker Compose e Testcontainers

## Como funciona

O projeto tem duas fases independentes:

1. **Ingestão** — ao receber um PDF, lê página por página, divide o texto em chunks (300 tokens com 60 de sobreposição), gera o embedding de cada chunk e grava o texto, os metadados e o vetor na tabela `vector_store`. Também registra o status na tabela `documentos`. O mesmo PDF não é indexado duas vezes (controle por SHA-256).
2. **Consulta** — gera o embedding da pergunta, busca no pgvector os chunks mais parecidos (top 5, similaridade mínima 0,55), monta um prompt com esses trechos e pede a resposta ao modelo de chat. A resposta vem com a lista de citações (arquivo, página, trecho). Se nenhum chunk passar do limiar, o modelo nem é chamado e a API devolve uma mensagem fixa de "não encontrei informação suficiente".

A aplicação também ingere automaticamente os PDFs de `data/docs` na subida (no Compose, `RAG_INGESTAO_INICIAL=true`).

## Como rodar

Pré-requisitos: Docker com Compose v2. Na primeira execução o Compose baixa os modelos do Ollama.

```bash
cp .env.example .env   # opcional; os defaults funcionam
docker compose up --build
```

Acompanhe a subida:

```bash
docker compose ps
docker compose logs -f ollama-models
docker compose logs -f app
curl http://localhost:8080/actuator/health
```

Se as portas 8080, 5432 ou 11434 estiverem ocupadas, remapeie `APP_PORT`, `POSTGRES_PORT` e `OLLAMA_PORT` no `.env`.

Para desenvolvimento sem container da aplicação, use o Maven Wrapper incluído (`./mvnw`) com Java 21.

## Usando a API

### Testar pelo Swagger

Com a aplicação no ar, abra a interface interativa em:

- Swagger UI: <http://localhost:8080/swagger-ui.html>
- OpenAPI JSON: <http://localhost:8080/v3/api-docs>

Lá dá para executar todos os endpoints sem `curl`: envie um PDF em `POST /documentos`, faça uma pergunta em `POST /perguntas` ou teste o streaming em `POST /perguntas/stream`, usando o botão **"Try it out"** de cada operação.

### Exemplos com curl

**Perguntar:**

```bash
curl -s -X POST http://localhost:8080/perguntas \
  -H "Content-Type: application/json" \
  -d '{"pergunta": "Qual é o prazo para troca ou devolução?"}'
```

Resposta:

```json
{
  "resposta": "O prazo é de 30 dias corridos após o recebimento [politica-de-trocas.pdf, p. 1].",
  "citacoes": [
    {
      "documentoId": "2e9e...",
      "arquivo": "politica-de-trocas.pdf",
      "pagina": 1,
      "similaridade": 0.81,
      "trecho": "A Loja Aurora aceita troca ou devolução em até 30 dias..."
    }
  ],
  "contextoEncontrado": true,
  "chunksRecuperados": 3
}
```

**Streaming (SSE):**

```bash
curl -N -X POST http://localhost:8080/perguntas/stream \
  -H "Content-Type: application/json" \
  -d '{"pergunta": "Qual é a garantia do fone Aurora X?"}'
```

Eventos: `citacoes`, `token`, `fim` e `erro`.

**Enviar um PDF:**

```bash
curl -s -X POST http://localhost:8080/documentos \
  -F "arquivo=@data/docs/politica-de-trocas.pdf"
```

Resposta nova: HTTP `201`. Reenvio do mesmo arquivo: HTTP `200` com `"duplicado": true`.

**Listar, consultar e excluir:**

```bash
curl -s http://localhost:8080/documentos
curl -s http://localhost:8080/documentos/{id}
curl -s -X DELETE http://localhost:8080/documentos/{id}
```

A exclusão remove o registro e os chunks do documento.

### Endpoints

| Método | Caminho | Descrição |
|---|---|---|
| `POST` | `/documentos` | Upload de PDF e indexação |
| `GET` | `/documentos` | Lista os documentos indexados |
| `GET` | `/documentos/{id}` | Consulta um documento |
| `DELETE` | `/documentos/{id}` | Remove o documento e seus chunks |
| `POST` | `/perguntas` | Pergunta com resposta e citações |
| `POST` | `/perguntas/stream` | Pergunta com streaming SSE |
| `GET` | `/actuator/health` | Healthcheck |
| `GET` | `/swagger-ui.html` | Swagger UI para testar a API no navegador |

## Configuração

As variáveis principais estão documentadas em `.env.example`. As mais usadas:

| Variável | Default | Descrição |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/rag` | Conexão com o PostgreSQL |
| `DB_USERNAME` / `DB_PASSWORD` | `rag` / `rag` | Credenciais do banco |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | Endpoint do Ollama |
| `OLLAMA_CHAT_MODEL` | `qwen3.5:2b` | Modelo de chat |
| `OLLAMA_EMBEDDING_MODEL` | `embeddinggemma:300m` | Modelo de embeddings |
| `RAG_INGESTAO_INICIAL` | `false` (Compose: `true`) | Ingere `data/docs` na subida |
| `RAG_CHUNK_SIZE` / `RAG_CHUNK_OVERLAP` | `300` / `60` | Chunking em tokens |
| `RAG_TOP_K` / `RAG_SIMILARIDADE_MINIMA` | `5` / `0.55` | Busca vetorial |

A configuração fica em `application.yml`; os testes usam `application-test.yml`.

## Testes

```bash
./mvnw verify
```

Os testes de integração usam **Testcontainers** com `pgvector/pgvector:pg18` e modelos falsos, sem precisar de Ollama. Também há um teste de avaliação `recall@k` sobre um conjunto rotulado.

## Estrutura

```text
.
├── data/docs/                  # PDFs fictícios da Loja Aurora
├── src/main/java/com/exemplo/rag
│   ├── comum/                  # erros padronizados
│   ├── config/                 # propriedades e OpenAPI
│   ├── consulta/               # busca, prompt, SSE e controller
│   └── documento/              # ingestão, JPA, DTOs e controller
├── src/main/resources
│   ├── db/migration/           # Flyway: vector_store e documentos
│   └── application.yml
├── src/test/java               # testes unitários, integração e recall@k
├── docker-compose.yml
├── Dockerfile
└── ARCHITECTURE.md             # detalhes técnicos
```

## Limitações

- Sem autenticação/autorização nem rate limiting.
- Só PDFs com texto extraível (sem OCR para escaneados).
- Ingestão síncrona; PDFs grandes mantêm a requisição aberta.
- Sem memória conversacional nem multi-tenant.
- Uma dimensão de embedding por tabela (`vector(768)`); trocar o modelo exige recriar o banco (`docker compose down -v`) e reingerir tudo.
- O conteúdo dos PDFs é tratado como não confiável, mas a proteção contra prompt injection é uma mitigação, não uma garantia.
- Modelos pequenos rodando em CPU podem ter respostas menos precisas ou estourar memória em máquinas com pouca RAM.

## Licença

MIT. Veja [LICENSE](LICENSE).
