package io.github.m1ffer.prices.service.dto;

import java.math.BigDecimal;
import java.time.Instant;

public record PriceResponse(String symbol, BigDecimal price, Instant fetchedAt) {}
