package io.github.m1ffer.prices.exception;

import java.util.Collection;
import java.util.List;

public class SymbolNotFoundException extends RuntimeException {
    public SymbolNotFoundException(String message) {
        super(message);
    }

    public static SymbolNotFoundException fromName(String symbolName) {
        return new SymbolNotFoundException("Unknown symbol: %s".formatted(symbolName));
    }

    public static SymbolNotFoundException fromNames(Collection<String> symbolsNames) {
        return symbolsNames.size() == 1 ?
                fromName(symbolsNames.stream().findAny().get())
                :
                new SymbolNotFoundException("Unknown symbols: %s"
                        .formatted(symbolsNames.toString()));
    }
}
