package io.github.m1ffer.prices.service.dto;

import java.time.Instant;

public interface PriceTrendDetails {
    long count();

    Instant firstDate();

    Instant lastDate();

    Enum<?> trend();
}
