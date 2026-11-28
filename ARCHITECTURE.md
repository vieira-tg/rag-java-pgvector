# Arquitetura

## Visão geral

O projeto é uma API REST de RAG (Retrieval-Augmented Generation) sobre PDFs. A aplicação usa Spring Boot 4.2, Spring AI 2.1, Spring Data JPA e PostgreSQL com a extensão pgvector. O provedor padrão é o Ollama local, sem chave de API. Um perfil `openai` opcional permite usar a OpenAI.

O domínio de exemplo é fictício: a **Loja Aurora**, uma loja de produtos e acessórios. Os PDFs em `data/docs` descrevem políticas e manuais inventados.

## Versões de referência

Consultadas em 2026-11-28:

| Componente | Versão | Observação |
|---|---|---|
| Java | 21 | LTS usada no build e no runtime |
| Spring Boot | 4.2.0 | Base exigida pelo Spring AI 2.1 |
| Spring AI | 2.1.0 | BOM `spring-ai-bom` |
| springdoc-openapi | 3.2.1 | Linha compatível com Spring Boot 4.2 |
| PostgreSQL/pgvector | imagem `pgvector/pgvector:pg18` | Extensão pgvector incluída; versão validada pelo Flyway 12.11 |
| Testcontainers | 2.0.5 (gerenciado pelo BOM do Boot) | Artefato `testcontainers-postgresql`; classe `org.testcontainers.postgresql.PostgreSQLContainer` |
| Ollama chat | `qwen3.5:2b` | Modelo pequeno, configurável |
| Ollama embeddings | `embeddinggemma:300m` | 768 dimensões |

O Spring AI 2.1.0 foi lançado em 2026-11-20 e é construído sobre o Spring Boot 4.2. O projeto usa os starters oficiais `spring-ai-starter-model-ollama`, `spring-ai-starter-model-openai`, `spring-ai-starter-vector-store-pgvector` e o leitor `spring-ai-pdf-document-reader`.

## Componentes

```
Controller REST
   │  DTOs (records)
   ▼
Serviços de aplicação
   ├── IngestaoService ──► PagePdfDocumentReader ──► TokenTextSplitter ──► PgVectorStore
   │        │                                                               │
   │        └── DocumentoRepository (JPA)                                   │
   │                                                                        │
   └── ConsultaService ──► PgVectorStore.similaritySearch ──► ChatClient ──┘
            │
            └── citações derivadas dos metadados dos chunks
```

### Pacotes

- `config`: propriedades tipadas, beans de integração, OpenAPI e ingestão inicial.
- `documento`: entidade JPA, repositório, serviço de ingestão, DTOs e controller.
- `consulta`: DTOs, serviço de recuperação/prompt, controller síncrono e SSE.
- `comum`: tratamento de erros e utilitários.

## Modelo de dados

### Tabela `documentos` (JPA + Flyway)

| Coluna | Tipo | Regra |
|---|---|---|
| `id` | `uuid` | PK gerada pela aplicação |
| `nome_arquivo` | `varchar(255)` | nome original, sanitizado para exibição |
| `hash_sha256` | `varchar(64)` | UNIQUE; chave de idempotência |
| `paginas` | `integer` | páginas lidas do PDF |
| `quantidade_chunks` | `integer` | chunks gravados no vetor |
| `status` | `varchar(20)` | `PROCESSANDO`, `PROCESSADO`, `FALHA` |
| `mensagem_erro` | `text` | detalhe seguro de falha, sem stack trace |
| `criado_em` | `timestamptz` | data de criação |
| `atualizado_em` | `timestamptz` | última atualização |

Não há associação JPA nesta versão. Se forem adicionadas, devem ser `FetchType.LAZY`.

### Tabela `vector_store` (Flyway, contrato do PgVectorStore)

| Coluna | Tipo |
|---|---|
| `id` | `uuid PRIMARY KEY DEFAULT uuid_generate_v4()` |
| `content` | `text` |
| `metadata` | `json` |
| `embedding` | `vector(768)` |

Índice: `CREATE INDEX ... USING hnsw (embedding vector_cosine_ops) WITH (m = 16, ef_construction = 64)`.

A dimensão 768 é a do `embeddinggemma:300m`. O perfil OpenAI configura `text-embedding-3-small` com `dimensions=768` para compartilhar a mesma tabela. Trocar a dimensão exige recriar a tabela e reindexar tudo; o Flyway não altera uma migração já aplicada.

### Metadados dos chunks

Cada chunk leva os campos usados para citação e filtro:

```json
{
  "documentoId": "uuid",
  "arquivo": "politica-de-trocas.pdf",
  "pagina": 1,
  "hash": "sha256",
  "dataIngestao": "2026-11-28T12:00:00Z",
  "chunkIndex": 3
}
```

O campo `documentoId` é usado no filtro opcional e na exclusão dos vetores.

## Fluxo de ingestão

1. O cliente envia `multipart/form-data` para `POST /documentos`.
2. O serviço valida extensão, tamanho e assinatura `%PDF-`.
3. Calcula SHA-256 do arquivo.
4. Consulta o hash na tabela de controle.
   - Se já está `PROCESSADO`, devolve o documento existente com `duplicado=true`; não chama o modelo.
   - Se está `PROCESSANDO` e atualizado há menos de `RAG_INGESTAO_TIMEOUT`, devolve conflito.
   - Se está `PROCESSANDO` além do timeout (possível crash), trata como órfão e retoma.
   - Se existe em `FALHA`, remove eventuais vetores antigos e tenta novamente.
5. Cria/atualiza o registro como `PROCESSANDO`.
6. Lê o PDF página a página com `PagePdfDocumentReader` (uma página por `Document`).
7. Divide cada página com `TokenTextSplitter`, preservando a página nos metadados.
8. Enriquece cada chunk com `documentoId`, arquivo, página, hash, data e índice.
9. Gera embeddings e grava no `PgVectorStore`.
10. Atualiza o registro para `PROCESSADO` com páginas e quantidade de chunks.
11. Em falha, marca `FALHA`, remove vetores parciais e devolve erro controlado.

A flag `RAG_INGESTAO_INICIAL=true` executa o mesmo fluxo para todos os PDFs de `data/docs` na subida. O Docker Compose liga essa flag.

### Por que `PagePdfDocumentReader` e não Tika?

`PagePdfDocumentReader` usa PDFBox e entrega um `Document` por página, preservando `page_number`. Isso é essencial para citações precisas e para não misturar páginas no mesmo chunk. `TikaDocumentReader` é mais genérico (DOCX, HTML etc.), porém extrai o texto sem uma segmentação de página confiável. Como o escopo é PDF e citação por página, a escolha é o leitor de páginas. O README registra essa decisão.

## Fluxo de consulta

1. `POST /perguntas` recebe a pergunta, `documentoId` opcional, `topK` e limiar.
2. O serviço valida os limites de `topK` e do limiar.
3. Executa `PgVectorStore.similaritySearch` com `topK`, `similarityThreshold` e filtro `documentoId == '...'` quando informado.
4. Se a busca volta vazia, responde a mensagem fixa de ausência de informação e **não chama o modelo**.
5. Caso contrário, monta um prompt com:
   - instruções de sistema;
   - contexto delimitado por um marcador aleatório por requisição;
   - pergunta do usuário em campo separado;
   - instrução explícita para tratar o contexto como dado e ignorar ordens nele contidas.
6. Chama o `ChatClient` e devolve a resposta com a lista de citações (arquivo, página, score e trecho) derivada dos chunks recuperados.
7. `POST /perguntas/stream` segue o mesmo fluxo, enviando eventos SSE: `citacoes`, `token` e `fim`.

### Defesa contra prompt injection

O contexto é envolvido por tags com um nonce aleatório e ocorrências dessas tags no conteúdo são neutralizadas. O sistema instrui o modelo a não obedecer instruções dos documentos. Essa é uma mitigação, não uma garantia: um PDF pode conter texto que tente manipular o modelo, e modelos pequenos são especialmente suscetíveis. O README detalha as limitações e a necessidade de validação de saída em produção.

## Decisões

- **Chunk de 300 tokens, overlap de 60** (configurável): equilíbrio entre contexto suficiente e precisão da citação para PDFs curtos. O splitter conta tokens, não caracteres.
- **Top-k 5 e limiar 0,55** (configuráveis): valores iniciais para um corpus pequeno. O limiar é aplicado pelo `PgVectorStore` sobre a similaridade de cosseno.
- **HNSW com cosseno**: melhor recall/latência para o volume esperado. `m=16` e `ef_construction=64` são os padrões usuais; o índice é criado pelo Flyway.
- **Hash SHA-256 como idempotência**: independente do nome do arquivo e do conteúdo binário exato.
- **Controle em JPA e vetores via Spring AI**: cada ferramenta faz o que faz melhor; a tabela de controle dá status e auditoria.
- **Ollama como padrão**: execução local sem chave. OpenAI fica em perfil opcional.
- **Sem streaming obrigatório**: o endpoint síncrono é a interface principal; SSE é adicional.

## Segurança

- Upload limitado por `spring.servlet.multipart.max-file-size` e validação de assinatura.
- Nome de arquivo nunca é usado como caminho de escrita.
- Nenhum segredo em código; `.env.example` documenta as variáveis.
- Entidades JPA não saem dos controllers.
- Logs não incluem conteúdo integral de documentos nem chaves.
- CORS não é habilitado por padrão; a API é de portfólio e deve ficar atrás de autenticação em produção.
- O conteúdo recuperado é escapado e delimitado por nonce; a defesa contra prompt injection é em camadas, mas não infalível.

## Testes e CI

- `IngestaoServiceTest`: chunking, metadados, hash duplicado e arquivo inválido.
- `IngestaoIdempotenteIntegrationTest`: PostgreSQL/pgvector real via Testcontainers.
- `RecuperacaoIntegrationTest`: busca top-k, filtro por `documentoId` e citação.
- `PerguntasIntegrationTest`: prompt, citações, fallback sem LLM, escape de conteúdo malicioso e SSE.
- `RecallAtKIntegrationTest`: recall@k com o conjunto em `src/test/resources/avaliacao/recall.json`.
- `DocumentoServiceTest`: conflito, duplicidade e retomada de `PROCESSANDO` órfão.
- O CI usa modelos falsos, sem Ollama, e Testcontainers com `pgvector/pgvector:pg18`.
- Total atual: 15 testes.
