package io.github.m1ffer.prices.api;

import io.github.m1ffer.prices.api.request.AlgorithmRequest;
import io.github.m1ffer.prices.api.request.CursorDateTimeRangeRequest;
import io.github.m1ffer.prices.api.request.DateTimeRangeRequest;
import io.github.m1ffer.prices.api.request.SymbolRequest;
import io.github.m1ffer.prices.api.swagger.PriceApi;
import io.github.m1ffer.prices.api.validation.ApiConstraints;
import io.github.m1ffer.prices.service.PriceService;
import io.github.m1ffer.prices.service.dto.PricePageResponse;
import io.github.m1ffer.prices.service.dto.PriceResponse;
import io.github.m1ffer.prices.service.dto.PriceTrendResponse;
import io.github.m1ffer.prices.service.dto.SortDirection;
import io.github.m1ffer.prices.service.dto.StatisticsPriceResponse;
import io.github.m1ffer.prices.service.dto.SymbolResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/prices")
@RequiredArgsConstructor
public class PriceController implements PriceApi {
    private final PriceService priceService;

    @Override
    @GetMapping("/symbols")
    public List<SymbolResponse> getAllSymbols() {
        return priceService.getAllSymbols();
    }

    @Override
    @GetMapping("/latest")
    public List<PriceResponse> getLatestPrices(
            @RequestParam(required = false)
            List<SymbolRequest> symbols
    ) {
        List<String> symbolsList = symbols == null
                ? null
                : symbols.stream()
                        .map(SymbolRequest::symbol)
                        .toList();
        return priceService.getLatestPrices(symbolsList);
    }

    @Override
    @GetMapping
    public PricePageResponse getPrices(
            SymbolRequest symbolRequest,
            CursorDateTimeRangeRequest range,
            @RequestParam(defaultValue = ApiConstraints.DEFAULT_PAGE_SIZE)
            Integer size,
            @RequestParam(defaultValue = ApiConstraints.DEFAULT_SORT_DIRECTION)
            SortDirection direction
    ) {
        return priceService.getPage(
                symbolRequest.symbol(),
                range.from(),
                range.to(),
                size,
                range.cursor(),
                direction
        );
    }

    @Override
    @GetMapping("/statistics")
    public StatisticsPriceResponse getStatistics(
            SymbolRequest symbolRequest,
            DateTimeRangeRequest range
    ) {
        return priceService.getStatistics(
                symbolRequest.symbol(),
                range.from(),
                range.to()
        );
    }

    @Override
    @GetMapping("/trend")
    public PriceTrendResponse getPriceTrend(
            SymbolRequest symbolRequest,
            DateTimeRangeRequest range,
            AlgorithmRequest algorithm
    ) {
        return priceService.getTrend(
                symbolRequest.symbol(),
                range.from(),
                range.to(),
                algorithm.algorithm()
        );
    }
}
