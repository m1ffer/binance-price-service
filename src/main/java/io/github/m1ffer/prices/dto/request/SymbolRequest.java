package io.github.m1ffer.prices.dto.request;

import jakarta.validation.constraints.NotBlank;

import java.util.Locale;

public record SymbolRequest(
        @NotBlank
        String symbol)
{
    public SymbolRequest {
        symbol = symbol == null ? null : symbol.trim().toUpperCase(Locale.ROOT);
    }
}
