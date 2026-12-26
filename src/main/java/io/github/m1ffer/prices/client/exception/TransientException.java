package io.github.m1ffer.prices.client.exception;

public class TransientException extends RuntimeException {
    public TransientException(String message) {
        super(message);
    }
    public TransientException(String message, RuntimeException cause) {
        super(message, cause);
    }
}
