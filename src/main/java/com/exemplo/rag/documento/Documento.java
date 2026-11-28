package com.exemplo.rag.documento;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

/**
 * Controle interno de um PDF ingerido.
 *
 * <p>Esta entidade nunca é serializada por um endpoint. A API sempre devolve
 * um DTO do tipo record. Não há associações JPA nesta versão; se forem
 * adicionadas, devem usar {@code FetchType.LAZY}.</p>
 */
@Entity
@Table(name = "documentos")
public class Documento {

    @Id
    private UUID id;

    @Column(name = "nome_arquivo", nullable = false, length = 255)
    private String nomeArquivo;

    @Column(name = "hash_sha256", nullable = false, unique = true, length = 64)
    private String hashSha256;

    @Column(nullable = false)
    private int paginas;

    @Column(name = "quantidade_chunks", nullable = false)
    private int quantidadeChunks;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private StatusDocumento status;

    @Column(name = "mensagem_erro")
    private String mensagemErro;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    /**
     * Construtor exigido pelo JPA.
     */
    protected Documento() {
    }

    private Documento(UUID id, String nomeArquivo, String hashSha256, Instant agora) {
        this.id = id;
        this.nomeArquivo = nomeArquivo;
        this.hashSha256 = hashSha256;
        this.paginas = 0;
        this.quantidadeChunks = 0;
        this.status = StatusDocumento.PROCESSANDO;
        this.criadoEm = agora;
        this.atualizadoEm = agora;
    }

    /**
     * Cria o registro de controle já em processamento.
     */
    public static Documento iniciar(UUID id, String nomeArquivo, String hashSha256, Instant agora) {
        return new Documento(id, nomeArquivo, hashSha256, agora);
    }

    /**
     * Reinicia um registro que falhou, mantendo o mesmo id e hash.
     */
    public void reiniciarProcessamento(Instant agora) {
        this.status = StatusDocumento.PROCESSANDO;
        this.mensagemErro = null;
        this.paginas = 0;
        this.quantidadeChunks = 0;
        this.atualizadoEm = agora;
    }

    /**
     * Marca a ingestão como concluída.
     */
    public void concluir(int paginas, int quantidadeChunks, Instant agora) {
        this.status = StatusDocumento.PROCESSADO;
        this.paginas = paginas;
        this.quantidadeChunks = quantidadeChunks;
        this.mensagemErro = null;
        this.atualizadoEm = agora;
    }

    /**
     * Registra uma falha sem vazar stack trace para o cliente.
     */
    public void falhar(String mensagemSegura, Instant agora) {
        this.status = StatusDocumento.FALHA;
        this.mensagemErro = mensagemSegura;
        this.atualizadoEm = agora;
    }

    public UUID getId() {
        return id;
    }

    public String getNomeArquivo() {
        return nomeArquivo;
    }

    public String getHashSha256() {
        return hashSha256;
    }

    public int getPaginas() {
        return paginas;
    }

    public int getQuantidadeChunks() {
        return quantidadeChunks;
    }

    public StatusDocumento getStatus() {
        return status;
    }

    public String getMensagemErro() {
        return mensagemErro;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
