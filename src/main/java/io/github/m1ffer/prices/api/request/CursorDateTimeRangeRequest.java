package io.github.m1ffer.prices.api.request;

import io.github.m1ffer.prices.api.validation.SupportedDate;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.PastOrPresent;

import java.time.Instant;

public record CursorDateTimeRangeRequest(
        @SupportedDate
        @PastOrPresent
        Instant from,
        @SupportedDate
        @PastOrPresent
        Instant to,
        @SupportedDate
        @PastOrPresent
        Instant cursor
) implements DateTimeRange {
    @AssertTrue(message = "Parameter 'cursor' must be between 'from' and 'to'")
    public boolean isCursorWithinRange() {
        if (cursor == null) {
            return true;
        }
        boolean isFromValid = from == null || !cursor.isBefore(from);
        boolean isToValid = to == null || !cursor.isAfter(to);
        return isFromValid && isToValid;
    }
}
