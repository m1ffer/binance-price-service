package io.github.m1ffer.prices.service.dto;

import java.time.Instant;
import java.util.List;

//symbol повторяется каждый раз, для MVP нормально
public record PricePageResponse(
        List<PriceResponse> items,
        Instant nextCursor,
        int size,
        boolean hasNext
) {}
