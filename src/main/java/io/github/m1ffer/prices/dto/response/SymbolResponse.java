package io.github.m1ffer.prices.dto.response;

import io.github.m1ffer.prices.model.Symbol;

public record SymbolResponse(String name) {
    public static SymbolResponse fromSymbol(Symbol symbol) {
        return new SymbolResponse(symbol.getName());
    }
}
