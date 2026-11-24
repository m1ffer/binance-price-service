package io.github.m1ffer.prices.dto.response;

import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.PriceRepository;

import java.math.BigDecimal;
import java.time.Instant;

public record StatisticsPriceResponse(
        SymbolResponse symbol,
        Instant from,
        Instant to,
        BigDecimal average,
        BigDecimal min,
        BigDecimal max,
        Long count
) {
    public static StatisticsPriceResponse from(
            SymbolResponse symbolResponse,
            Instant from,
            Instant to,
            PriceRepository.StatResp statResp
    ) {
        return new StatisticsPriceResponse(symbolResponse, from, to, statResp.average(), statResp.min(), statResp.max(), statResp.count());
    }

    public static StatisticsPriceResponse from(
            Symbol symbol,
            Instant from,
            Instant to,
            PriceRepository.StatResp statResp
    ) {
        return from(SymbolResponse.fromSymbol(symbol), from, to, statResp);
    }
}
