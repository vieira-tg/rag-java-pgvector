package com.exemplo.rag.documento;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serviço de persistência do controle de documentos.
 *
 * <p>As operações de reserva usam transação curta. A geração de embeddings
 * acontece fora desta classe, para não manter uma transação aberta durante
 * chamadas ao provedor de modelos.</p>
 */
@Service
public class DocumentoService {

    private final DocumentoRepository repository;

    public DocumentoService(DocumentoRepository repository) {
        this.repository = repository;
    }

    /**
     * Reserva o documento pelo hash. Se já existe processado, devolve o
     * registro sem reindexar. Se falhou, permite nova tentativa. Se está em
     * processamento, sinaliza conflito.
     */
    @Transactional
    public ReservaDocumento reservar(String nomeArquivo, String hashSha256, Duration timeoutProcessamento) {
        Instant agora = Instant.now();
        UUID id = UUID.randomUUID();
        int inseridos = repository.inserirSeAusente(id, nomeArquivo, hashSha256, agora);

        if (inseridos == 1) {
            Documento novo = repository.findById(id).orElseThrow();
            return new ReservaDocumento(novo, false, false);
        }

        Documento existente = repository.findByHashSha256(hashSha256)
                .orElseThrow(() -> new IllegalStateException("Documento não encontrado após conflito de hash."));

        if (existente.getStatus() == StatusDocumento.PROCESSADO) {
            return new ReservaDocumento(existente, true, false);
        }

        if (existente.getStatus() == StatusDocumento.PROCESSANDO) {
            Instant limite = agora.minus(timeoutProcessamento);
            if (existente.getAtualizadoEm().isAfter(limite)) {
                throw new IngestaoEmAndamentoException(existente.getId());
            }

            // Um processo anterior pode ter sido encerrado no meio da indexação.
            // Após o timeout, tratamos o estado como órfão e permitimos a retomada.
            existente.reiniciarProcessamento(agora);
            repository.save(existente);
            return new ReservaDocumento(existente, false, true);
        }

        // O documento falhou em uma tentativa anterior: reutiliza o id e limpa o erro.
        existente.reiniciarProcessamento(agora);
        repository.save(existente);
        return new ReservaDocumento(existente, false, true);
    }

    @Transactional(readOnly = true)
    public List<Documento> listar() {
        return repository.findAllByOrderByCriadoEmDesc();
    }

    @Transactional(readOnly = true)
    public Documento buscar(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new DocumentoNaoEncontradoException(id));
    }

    @Transactional
    public void concluir(UUID id, int paginas, int quantidadeChunks) {
        Documento documento = buscar(id);
        documento.concluir(paginas, quantidadeChunks, Instant.now());
        repository.save(documento);
    }

    @Transactional
    public void falhar(UUID id, String mensagemSegura) {
        Documento documento = buscar(id);
        documento.falhar(mensagemSegura, Instant.now());
        repository.save(documento);
    }

    /**
     * Remove o registro de controle. A remoção dos vetores é feita pelo
     * serviço de ingestão, na mesma transação.
     */
    @Transactional
    public void remover(UUID id) {
        Documento documento = buscar(id);
        repository.delete(documento);
    }

    /**
     * Resultado interno da reserva de ingestão.
     */
    public record ReservaDocumento(Documento documento, boolean duplicado, boolean retentativa) {
    }
}
