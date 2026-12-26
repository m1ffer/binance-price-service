package io.github.m1ffer.prices.api.request;

import io.github.m1ffer.prices.model.Symbol;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SymbolRequest(
        @NotBlank
        @Size(max = Symbol.SYMBOL_MAX_LENGTH)
        String symbol
) {}
