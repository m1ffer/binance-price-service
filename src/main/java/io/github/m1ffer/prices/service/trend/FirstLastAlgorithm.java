package io.github.m1ffer.prices.service.trend;

import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.FirstLastRepository;
import io.github.m1ffer.prices.service.dto.PriceTrendDetails;
import io.github.m1ffer.prices.service.dto.SimpleTrend;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

@Component
@RequiredArgsConstructor
public class FirstLastAlgorithm implements Algorithm {
    public static final String NAME = "first_last";

    private final FirstLastRepository repository;

    @Override
    @Transactional(readOnly = true)
    public PriceTrendDetails calculate(Symbol symbol, Instant from, Instant to) {
        Optional<Price> optionalFirst = repository.findFirst(symbol, from, to);
        if (optionalFirst.isEmpty()) {
            return new FirstLastTrendDetails(0, SimpleTrend.UNKNOWN, null, null, null, null);
        }
        Price first = optionalFirst.get();

        Price last = repository.findLast(symbol, from, to)
                .orElseThrow(() -> new IllegalStateException(
                        "Last price not found despite first price existing for symbol=%s, from=%s, to=%s"
                                .formatted(symbol.getName(), from, to)
                ));

        if (first.getFetchedAt().equals(last.getFetchedAt())) {
            return new FirstLastTrendDetails(1, SimpleTrend.UNKNOWN,
                    first.getFetchedAt(), last.getFetchedAt(), first.getPrice(), last.getPrice());
        }
        SimpleTrend trend = resolveTrend(first.getPrice(), last.getPrice());
        return new FirstLastTrendDetails(
                2, trend, first.getFetchedAt(), last.getFetchedAt(), first.getPrice(), last.getPrice());
    }

    @Override
    public String getName() {
        return NAME;
    }

    private SimpleTrend resolveTrend(BigDecimal firstPrice, BigDecimal lastPrice) {
        int cmp = lastPrice.compareTo(firstPrice);
        if (cmp > 0) {
            return SimpleTrend.UPWARD;
        }
        if (cmp < 0) {
            return SimpleTrend.DOWNWARD;
        }
        return SimpleTrend.FLAT;
    }

    public record FirstLastTrendDetails(
            long count,
            SimpleTrend trend,
            Instant firstDate,
            Instant lastDate,
            BigDecimal first,
            BigDecimal last
    ) implements PriceTrendDetails {}
}
