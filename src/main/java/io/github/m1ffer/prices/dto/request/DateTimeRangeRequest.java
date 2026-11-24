package io.github.m1ffer.prices.dto.request;

import java.time.Instant;

public record DateTimeRangeRequest(Instant from, Instant to) implements DateTimeRange {
    public DateTimeRangeRequest {
        from = DateTimeRange.normalizeFrom(from);
        to = DateTimeRange.normalizeTo(to);
    }
}
