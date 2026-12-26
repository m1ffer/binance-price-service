package io.github.m1ffer.prices.exception;

import java.util.Collection;

public class SymbolNotFoundException extends RuntimeException {
    public SymbolNotFoundException(String message) {
        super(message);
    }

    public static SymbolNotFoundException fromName(String symbolName) {
        return new SymbolNotFoundException("Unknown symbol: %s".formatted(symbolName));
    }

    public static SymbolNotFoundException fromNames(Collection<String> symbolNames) {
        if (symbolNames.size() == 1) {
            return fromName(symbolNames.iterator().next());
        }
        return new SymbolNotFoundException("Unknown symbols: %s".formatted(symbolNames));
    }
}
