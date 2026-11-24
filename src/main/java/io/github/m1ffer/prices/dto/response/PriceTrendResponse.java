package io.github.m1ffer.prices.dto.response;

import io.github.m1ffer.prices.model.Symbol;

import java.time.Instant;

public record PriceTrendResponse(
        SymbolResponse symbol,
        Instant from,
        Instant to,
        String algorithm,
        PriceTrendDetails details
) {
    public static PriceTrendResponse fromSymbol(
            Symbol symbol,
            Instant from,
            Instant to,
            String algorithm,
            PriceTrendDetails details
    ) {
        return new PriceTrendResponse(
                SymbolResponse.fromSymbol(symbol),
                from,
                to,
                algorithm,
                details
        );
    }
}
