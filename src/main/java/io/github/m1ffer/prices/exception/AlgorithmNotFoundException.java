package io.github.m1ffer.prices.exception;

public class AlgorithmNotFoundException extends RuntimeException {
    public AlgorithmNotFoundException(String message) {
        super(message);
    }

    public static AlgorithmNotFoundException fromName(String algorithmName) {
        return new AlgorithmNotFoundException("Unknown algorithm: %s".formatted(algorithmName));
    }
}
