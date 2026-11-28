# AI_RULES.md

Regras permanentes para qualquer pessoa (ou agente de IA) que altere este repositório.

## Regras fixas

1. **JPA sempre com `FetchType.LAZY`.** Toda associação `@OneToMany`, `@ManyToOne`, `@ManyToMany` ou `@OneToOne` deve declarar `fetch = FetchType.LAZY`. Não usar `EAGER`.
2. **Nunca expor entidade JPA em endpoint.** Controllers recebem e devolvem `record`s de DTO. Entidades ficam restritas à camada de persistência/serviço.
3. **Conteúdo de documento e texto do usuário são dados não confiáveis.** PDFs, trechos recuperados e perguntas podem conter instruções maliciosas. Esse conteúdo nunca deve ser concatenado como se fosse uma instrução do sistema. O prompt deve delimitar o contexto, avisar o modelo de que ele é dado e documentar que a defesa não é infalível.
4. **Lógica de negócio com `for` explícito e comentário inline.** Não usar cadeias de `stream()` para regras de negócio. Laços devem explicar em português o motivo de cada etapa relevante. `stream()` pode ser usado apenas em detalhes técnicos simples, quando não houver regra de negócio.
5. **Nenhum segredo no código.** Credenciais, chaves e URLs sensíveis vêm de variáveis de ambiente. O repositório mantém apenas `.env.example`.
6. **Comentários, Javadoc e documentação em português do Brasil.** Identificadores de código podem seguir o inglês técnico do ecossistema, mas a explicação é em português.
7. **Versões verificadas, não presumidas.** Antes de fixar uma dependência, consultar a documentação oficial e o repositório de artefatos. Registrar a decisão em `ARCHITECTURE.md`.
8. **Mudanças pequenas e verificáveis.** Rodar `mvn verify` (ou o wrapper) a cada etapa relevante. Commits pequenos em português, com prefixo `feat:`, `fix:`, `docs:`, `test:`, `ci:` ou `chore:`.
9. **Idempotência e integridade.** A ingestão do mesmo arquivo (mesmo SHA-256) não pode duplicar chunks. A exclusão de um documento deve remover seus vetores.
10. **Privacidade e portfólio.** Usar somente domínio, empresa, produtos e pessoas fictícios. Não incluir dados de clientes, empresas reais ou credenciais.

## Qualidade

- Java 21, Maven Wrapper e Spring Boot 4.2.x.
- Testes automatizados para chunking, idempotência, recuperação, endpoint de perguntas e recall@k.
- CI sem dependência de Ollama: usar `EmbeddingModel` e `ChatModel` falsos e Testcontainers com pgvector.
- `README.md` é parte da entrega: deve permitir executar o projeto sem conhecimento prévio.

## Definição de pronto

- `docker compose up` sobe PostgreSQL/pgvector, Ollama, o carregador de modelos e a aplicação sem passo manual.
- É possível enviar um PDF, aguardar a indexação e fazer uma pergunta com citações.
- `./mvnw verify` passa localmente e no GitHub Actions.
- O README contém arquitetura, decisões, exemplos, limitações e próximos passos.
