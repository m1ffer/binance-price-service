package io.github.m1ffer.prices.api.request;

import jakarta.validation.constraints.AssertTrue;

import java.time.Instant;

//TODO думать
public interface DateTimeRange {
    Instant from();

    Instant to();

    @AssertTrue(message = "Parameter 'to' must not be before 'from'")
    default boolean isValidRange() {
        return from() == null || to() == null || !to().isBefore(from());
    }
}
