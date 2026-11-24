package io.github.m1ffer.prices.dto.response;

import io.github.m1ffer.prices.model.Price;

import java.time.Instant;
import java.util.List;

//TODO подумать про отдельный класс маппер
//TODO подумать про перенос пакета
public record PricePageResponse(
        List<PriceResponse> items,
        Instant nextCursor,
        int size,
        boolean hasNext
) {
    public static PricePageResponse from(List<Price> items, Instant nextCursor, int size, boolean hasNext) {
        return new PricePageResponse(
                items.stream()
                        .map(PriceResponse::fromPrice)
                        .toList(),
                nextCursor,
                size,
                hasNext
        );
    }
}
