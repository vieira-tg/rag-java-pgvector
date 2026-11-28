package com.exemplo.rag.comum;

import com.exemplo.rag.consulta.ConsultaInvalidaException;
import com.exemplo.rag.consulta.FalhaConsultaException;
import com.exemplo.rag.documento.DocumentoNaoEncontradoException;
import com.exemplo.rag.documento.FalhaIngestaoException;
import com.exemplo.rag.documento.IngestaoEmAndamentoException;
import com.exemplo.rag.documento.IngestaoInvalidaException;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;

/**
 * Converte exceções em respostas JSON padronizadas, sem stack trace.
 */
@RestControllerAdvice
public class RestExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(RestExceptionHandler.class);

    @ExceptionHandler(IngestaoInvalidaException.class)
    public ResponseEntity<ErroResponse> ingestaoInvalida(IngestaoInvalidaException ex, HttpServletRequest request) {
        return erro(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    @ExceptionHandler(DocumentoNaoEncontradoException.class)
    public ResponseEntity<ErroResponse> documentoNaoEncontrado(
            DocumentoNaoEncontradoException ex, HttpServletRequest request) {
        return erro(HttpStatus.NOT_FOUND, ex.getMessage(), request);
    }

    @ExceptionHandler(IngestaoEmAndamentoException.class)
    public ResponseEntity<ErroResponse> ingestaoEmAndamento(
            IngestaoEmAndamentoException ex, HttpServletRequest request) {
        return erro(HttpStatus.CONFLICT,
                ex.getMessage() + " Documento em processamento: " + ex.getDocumentoId(), request);
    }

    @ExceptionHandler(FalhaIngestaoException.class)
    public ResponseEntity<ErroResponse> falhaIngestao(FalhaIngestaoException ex, HttpServletRequest request) {
        log.warn("Falha de ingestão: {}", ex.getMessage());
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, ex.getMessage(), request);
    }

    @ExceptionHandler(ConsultaInvalidaException.class)
    public ResponseEntity<ErroResponse> consultaInvalida(
            ConsultaInvalidaException ex, HttpServletRequest request) {
        return erro(HttpStatus.BAD_REQUEST, ex.getMessage(), request);
    }

    @ExceptionHandler(FalhaConsultaException.class)
    public ResponseEntity<ErroResponse> falhaConsulta(FalhaConsultaException ex, HttpServletRequest request) {
        log.warn("Falha de consulta: {}", ex.getMessage());
        return erro(HttpStatus.SERVICE_UNAVAILABLE, ex.getMessage(), request);
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ResponseEntity<ErroResponse> uploadGrande(
            MaxUploadSizeExceededException ex, HttpServletRequest request) {
        return erro(HttpStatus.CONTENT_TOO_LARGE, "O arquivo excede o limite configurado.", request);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErroResponse> validacao(
            MethodArgumentNotValidException ex, HttpServletRequest request) {
        StringBuilder detalhe = new StringBuilder();
        for (var erro : ex.getBindingResult().getFieldErrors()) {
            // Junta os campos inválidos em uma mensagem curta e legível.
            if (!detalhe.isEmpty()) {
                detalhe.append("; ");
            }
            detalhe.append(erro.getField()).append(": ").append(erro.getDefaultMessage());
        }
        return erro(HttpStatus.BAD_REQUEST, detalhe.toString(), request);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ErroResponse> corpoInvalido(
            HttpMessageNotReadableException ex, HttpServletRequest request) {
        return erro(HttpStatus.BAD_REQUEST, "Corpo da requisição inválido.", request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ErroResponse> tipoNaoSuportado(
            HttpMediaTypeNotSupportedException ex, HttpServletRequest request) {
        return erro(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Tipo de conteúdo não suportado.", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<ErroResponse> conflito(
            DataIntegrityViolationException ex, HttpServletRequest request) {
        return erro(HttpStatus.CONFLICT, "Conflito ao gravar os dados.", request);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErroResponse> inesperado(Exception ex, HttpServletRequest request) {
        log.error("Erro inesperado em {} {}.", request.getMethod(), request.getRequestURI(), ex);
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "Erro interno inesperado.", request);
    }

    private ResponseEntity<ErroResponse> erro(HttpStatus status, String detalhe, HttpServletRequest request) {
        ErroResponse corpo = new ErroResponse(
                Instant.now(),
                status.value(),
                status.getReasonPhrase(),
                detalhe,
                request.getRequestURI());
        return ResponseEntity.status(status).body(corpo);
    }
}
