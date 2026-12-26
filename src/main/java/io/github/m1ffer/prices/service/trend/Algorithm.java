package io.github.m1ffer.prices.service.trend;

import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.service.dto.PriceTrendDetails;

import java.time.Instant;

public interface Algorithm {
    PriceTrendDetails calculate(Symbol symbol, Instant from, Instant to);

    String getName();
}
