package br.com.vieiratg.rag.documento;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface DocumentoRepository extends JpaRepository<Documento, UUID> {

    Optional<Documento> findByHashSha256(String hashSha256);

    List<Documento> findAllByOrderByCriadoEmDesc();

    @Modifying
    @Query(value = """
            INSERT INTO documentos
                (id, nome_arquivo, hash_sha256, paginas, quantidade_chunks, status,
                 mensagem_erro, criado_em, atualizado_em)
            VALUES
                (:id, :nomeArquivo, :hashSha256, 0, 0, 'PROCESSANDO',
                 NULL, :agora, :agora)
            ON CONFLICT (hash_sha256) DO NOTHING
            """, nativeQuery = true)
    int inserirSeAusente(
            @Param("id") UUID id,
            @Param("nomeArquivo") String nomeArquivo,
            @Param("hashSha256") String hashSha256,
            @Param("agora") Instant agora);
}
