package io.github.m1ffer.prices.service;

import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.PriceRepository;
import io.github.m1ffer.prices.service.dto.PricePageResponse;
import io.github.m1ffer.prices.service.dto.PriceResponse;
import io.github.m1ffer.prices.service.dto.PriceTrendDetails;
import io.github.m1ffer.prices.service.dto.PriceTrendResponse;
import io.github.m1ffer.prices.service.dto.StatisticsPriceResponse;
import io.github.m1ffer.prices.service.dto.SymbolResponse;

import java.time.Instant;
import java.util.List;

public final class PriceResponseMapper {
    private PriceResponseMapper() {}

    public static SymbolResponse toSymbolResponse(Symbol symbol) {
        return new SymbolResponse(symbol.getName());
    }

    public static PriceResponse toPriceResponse(Price price) {
        return new PriceResponse(
                price.getSymbol().getName(),
                price.getPrice(),
                price.getFetchedAt()
        );
    }

    public static PricePageResponse toPricePageResponse(
            List<Price> items,
            Instant nextCursor,
            int size,
            boolean hasNext
    ) {
        return new PricePageResponse(
                items.stream()
                        .map(PriceResponseMapper::toPriceResponse)
                        .toList(),
                nextCursor,
                size,
                hasNext
        );
    }

    public static StatisticsPriceResponse toStatisticsPriceResponse(
            Symbol symbol,
            PriceRepository.StatisticsResponse statistics
    ) {
        return new StatisticsPriceResponse(
                symbol.getName(),
                statistics.from(),
                statistics.to(),
                statistics.average(),
                statistics.min(),
                statistics.max(),
                statistics.count()
        );
    }

    public static PriceTrendResponse toPriceTrendResponse(
            Symbol symbol,
            String algorithm,
            PriceTrendDetails details
    ) {
        return new PriceTrendResponse(
                symbol.getName(),
                algorithm,
                details
        );
    }
}
