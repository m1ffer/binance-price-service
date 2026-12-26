package io.github.m1ffer.prices.api.swagger;

import io.github.m1ffer.prices.api.request.AlgorithmRequest;
import io.github.m1ffer.prices.api.request.CursorDateTimeRangeRequest;
import io.github.m1ffer.prices.api.request.DateTimeRangeRequest;
import io.github.m1ffer.prices.api.request.SymbolRequest;
import io.github.m1ffer.prices.api.validation.ApiConstraints;
import io.github.m1ffer.prices.service.dto.PricePageResponse;
import io.github.m1ffer.prices.service.dto.PriceResponse;
import io.github.m1ffer.prices.service.dto.PriceTrendResponse;
import io.github.m1ffer.prices.service.dto.SortDirection;
import io.github.m1ffer.prices.service.dto.StatisticsPriceResponse;
import io.github.m1ffer.prices.service.dto.SymbolResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

@Tag(
        name = "Prices",
        description = "Cryptocurrency price history, latest quotes, statistics, and trend analysis"
)
public interface PriceApi {
    @Operation(
            summary = "List tracked symbols",
            description = "Returns all trading symbols currently tracked by the service, sorted alphabetically."
    )
    List<SymbolResponse> getAllSymbols();

    @Operation(
            summary = "Get latest prices",
            description = "Returns the most recent recorded price for each requested symbol, "
                    + "or for all tracked symbols if omitted."
    )
    List<PriceResponse> getLatestPrices(
            @Size(max = ApiConstraints.MAX_SYMBOLS_COUNT)
            List<@Valid SymbolRequest> symbols
    );

    @Operation(
            summary = "Get price history page",
            description = "Returns a cursor-paginated list of recorded prices for the specified symbol "
                    + "and optional time range."
    )
    PricePageResponse getPrices(
            @Valid SymbolRequest symbolRequest,
            @Valid CursorDateTimeRangeRequest range,
            @Positive
            @Max(ApiConstraints.MAX_PAGE_SIZE)
            Integer size,
            SortDirection direction
    );

    @Operation(
            summary = "Get price statistics",
            description = "Returns average, minimum, maximum, actual time bounds, and record count "
                    + "for the specified symbol and time range."
    )
    StatisticsPriceResponse getStatistics(
            @Valid SymbolRequest symbolRequest,
            @Valid DateTimeRangeRequest range
    );

    @Operation(
            summary = "Get price trend",
            description = "Calculates price trend direction and algorithm-specific details for the specified symbol "
                    + "and time range."
    )
    PriceTrendResponse getPriceTrend(
            @Valid SymbolRequest symbolRequest,
            @Valid DateTimeRangeRequest range,
            @Valid AlgorithmRequest algorithm
    );
}
