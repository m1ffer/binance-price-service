package io.github.m1ffer.prices.util;

import io.github.m1ffer.prices.model.Price;

import java.time.Instant;
import java.util.Locale;

public final class Normalizer {
    private Normalizer() {}

    public static String normalizeAlgorithmName(String algorithmName) {
        return normalizeUpper(algorithmName);
    }

    public static String normalizeSymbolName(String symbolName) {
        return normalizeUpper(symbolName);
    }

    public static Instant normalizeDate(Instant date) {
        return date != null ? date.truncatedTo(Price.TIMESTAMP_PRECISION) : null;
    }

    public static String defaultNormalize(String value) {
        return (value == null || value.isBlank()) ? null : value.strip();
    }

    public static String normalizeUpper(String value) {
        String normalized = defaultNormalize(value);
        return normalized != null ? normalized.toUpperCase(Locale.ROOT) : null;
    }
}
