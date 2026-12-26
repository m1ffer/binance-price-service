package io.github.m1ffer.prices.service.dto;

public record PriceTrendResponse(
        String symbol,
        String algorithm,
        PriceTrendDetails details
) {}
