package br.com.vieiratg.rag.documento;

public class IngestaoInvalidaException extends RuntimeException {

    public IngestaoInvalidaException(String message) {
        super(message);
    }

    public IngestaoInvalidaException(String message, Throwable cause) {
        super(message, cause);
    }
}
