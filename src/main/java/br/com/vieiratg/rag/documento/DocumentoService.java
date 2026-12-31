package br.com.vieiratg.rag.documento;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class DocumentoService {

    private final DocumentoRepository repository;

    public DocumentoService(DocumentoRepository repository) {
        this.repository = repository;
    }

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

            existente.reiniciarProcessamento(agora);
            repository.save(existente);
            return new ReservaDocumento(existente, false, true);
        }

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

    @Transactional
    public void remover(UUID id) {
        Documento documento = buscar(id);
        repository.delete(documento);
    }

    public record ReservaDocumento(Documento documento, boolean duplicado, boolean retentativa) {
    }
}
