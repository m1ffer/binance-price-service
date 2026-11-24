package io.github.m1ffer.prices.dto.request;

import jakarta.validation.constraints.AssertTrue;

import java.time.Instant;

public record CursorDateTimeRangeRequest(Instant from, Instant to, Instant cursor) implements DateTimeRange {
    @AssertTrue(message = "Parameter 'cursor' must be between 'from' and 'to'")
    public boolean isCursorWithinRange() {
        return cursor == null || (!cursor.isBefore(from) && !cursor.isAfter(to));
    }

    public CursorDateTimeRangeRequest {
        from = DateTimeRange.normalizeFrom(from);
        to = DateTimeRange.normalizeTo(to);
    }
}
