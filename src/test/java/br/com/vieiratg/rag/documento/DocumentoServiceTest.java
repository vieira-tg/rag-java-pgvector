package br.com.vieiratg.rag.documento;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Regras da reserva de ingestão, incluindo recuperação de PROCESSANDO órfão.
 */
class DocumentoServiceTest {

    private DocumentoRepository repository;
    private DocumentoService service;

    @BeforeEach
    void configurar() {
        repository = mock(DocumentoRepository.class);
        service = new DocumentoService(repository);
        when(repository.inserirSeAusente(any(), any(), any(), any())).thenReturn(0);
    }

    @Test
    void processandoRecenteRetornaConflito() {
        Documento documento = mock(Documento.class);
        when(documento.getStatus()).thenReturn(StatusDocumento.PROCESSANDO);
        when(documento.getAtualizadoEm()).thenReturn(Instant.now());
        when(documento.getId()).thenReturn(UUID.randomUUID());
        when(repository.findByHashSha256("hash")).thenReturn(Optional.of(documento));

        assertThrows(IngestaoEmAndamentoException.class,
                () -> service.reservar("arquivo.pdf", "hash", Duration.ofMinutes(10)));
    }

    @Test
    void processandoAntigoEhRetomado() {
        Documento documento = mock(Documento.class);
        when(documento.getStatus()).thenReturn(StatusDocumento.PROCESSANDO);
        when(documento.getAtualizadoEm()).thenReturn(Instant.now().minus(Duration.ofMinutes(11)));
        when(documento.getId()).thenReturn(UUID.randomUUID());
        when(repository.findByHashSha256("hash")).thenReturn(Optional.of(documento));

        DocumentoService.ReservaDocumento reserva = service.reservar(
                "arquivo.pdf", "hash", Duration.ofMinutes(10));

        assertFalse(reserva.duplicado());
        assertTrue(reserva.retentativa());
        verify(documento).reiniciarProcessamento(any());
        verify(repository).save(documento);
    }

    @Test
    void processadoEhDuplicadoSemReindexar() {
        Documento documento = mock(Documento.class);
        when(documento.getStatus()).thenReturn(StatusDocumento.PROCESSADO);
        when(documento.getId()).thenReturn(UUID.randomUUID());
        when(repository.findByHashSha256("hash")).thenReturn(Optional.of(documento));

        DocumentoService.ReservaDocumento reserva = service.reservar(
                "arquivo.pdf", "hash", Duration.ofMinutes(10));

        assertTrue(reserva.duplicado());
        assertFalse(reserva.retentativa());
    }
}
