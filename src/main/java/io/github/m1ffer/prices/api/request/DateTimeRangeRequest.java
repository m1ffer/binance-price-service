package io.github.m1ffer.prices.api.request;

import io.github.m1ffer.prices.api.validation.SupportedDate;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;

import java.time.Instant;

public record DateTimeRangeRequest(
        @NotNull
        @SupportedDate
        @PastOrPresent
        Instant from,
        @SupportedDate
        @PastOrPresent
        Instant to
) implements DateTimeRange {}
