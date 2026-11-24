package io.github.m1ffer.prices.dto.response;

import io.github.m1ffer.prices.model.Price;

import java.math.BigDecimal;
import java.time.Instant;

public record PriceResponse(SymbolResponse symbol, BigDecimal price, Instant fetchedAt) {
    public static PriceResponse fromPrice(Price price) {
        return new PriceResponse(
                SymbolResponse.fromSymbol(price.getSymbol()),
                price.getPrice(),
                price.getFetchedAt()
        );
    }
}
