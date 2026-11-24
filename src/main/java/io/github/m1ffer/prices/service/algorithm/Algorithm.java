package io.github.m1ffer.prices.service.algorithm;

import io.github.m1ffer.prices.dto.response.PriceTrendDetails;
import io.github.m1ffer.prices.model.Symbol;

import java.time.Instant;

public interface Algorithm {
    PriceTrendDetails calculate(Symbol symbol, Instant from, Instant to);
    String getName();
}
