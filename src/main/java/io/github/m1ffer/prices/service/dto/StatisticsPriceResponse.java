package io.github.m1ffer.prices.service.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record StatisticsPriceResponse(
        String symbol,
        Instant firstDate,
        Instant lastDate,
        BigDecimal average,
        BigDecimal min,
        BigDecimal max,
        Long count
) {}
