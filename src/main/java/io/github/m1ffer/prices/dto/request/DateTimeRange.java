package io.github.m1ffer.prices.dto.request;

import jakarta.validation.constraints.AssertTrue;

import java.time.Instant;
import java.util.Objects;

public interface DateTimeRange {
    String MIN_SUPPORTED_DATE_STRING = "1970-01-01T00:00:00Z";
    String MAX_SUPPORTED_DATE_STRING = "9999-12-31T23:59:59Z";

    Instant MIN_SUPPORTED_DATE = Instant.parse(MIN_SUPPORTED_DATE_STRING);
    Instant MAX_SUPPORTED_DATE = Instant.parse(MAX_SUPPORTED_DATE_STRING);

    Instant DEFAULT_FROM = MIN_SUPPORTED_DATE;
    Instant DEFAULT_TO = MAX_SUPPORTED_DATE;

    Instant from();

    Instant to();

    @AssertTrue(message = "Parameter 'to' must not be before 'from'")
    default boolean isValidRange() {
        return !to().isBefore(from());
    }

    @AssertTrue(message = "Parameter 'from' must be between " + MIN_SUPPORTED_DATE_STRING
            + " and " + MAX_SUPPORTED_DATE_STRING)
    default boolean isFromWithinSupportedRange() {
        return !from().isBefore(MIN_SUPPORTED_DATE) && !from().isAfter(MAX_SUPPORTED_DATE);
    }

    @AssertTrue(message = "Parameter 'to' must be between " + MIN_SUPPORTED_DATE_STRING
            + " and " + MAX_SUPPORTED_DATE_STRING)
    default boolean isToWithinSupportedRange() {
        return !to().isBefore(MIN_SUPPORTED_DATE) && !to().isAfter(MAX_SUPPORTED_DATE);
    }

    static Instant normalizeFrom(Instant from) {
        return Objects.requireNonNullElse(from, DEFAULT_FROM);
    }

    static Instant normalizeTo(Instant to) {
        return Objects.requireNonNullElse(to, DEFAULT_TO);
    }
}
