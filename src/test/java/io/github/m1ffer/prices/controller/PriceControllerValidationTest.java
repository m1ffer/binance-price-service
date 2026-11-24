package io.github.m1ffer.prices.controller;

import io.github.m1ffer.prices.dto.request.DateTimeRange;
import io.github.m1ffer.prices.dto.response.PricePageResponse;
import io.github.m1ffer.prices.dto.response.PriceTrendResponse;
import io.github.m1ffer.prices.dto.response.StatisticsPriceResponse;
import io.github.m1ffer.prices.dto.response.SymbolResponse;
import io.github.m1ffer.prices.exception.GlobalExceptionHandler;
import io.github.m1ffer.prices.exception.ValidationExceptionHandler;
import io.github.m1ffer.prices.service.PriceService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PriceController.class)
@Import({ValidationExceptionHandler.class, GlobalExceptionHandler.class})
class PriceControllerValidationTest {

    private static final String BASE_PATH = "/api/v1/prices";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PriceService priceService;

    @ParameterizedTest(name = "{0}")
    @MethodSource("validRequests")
    void validRequestsShouldReturn200(String description, String path, MultiValueMap<String, String> params)
            throws Exception {
        stubValidServiceResponses();

        mockMvc.perform(get(path)
                        .params(params)
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(status().isOk());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("invalidRequests")
    void invalidRequestsShouldReturn400(
            String description,
            String path,
            MultiValueMap<String, String> params,
            List<String> expectedErrors
    ) throws Exception {
        ResultActions result = mockMvc.perform(get(path)
                        .params(params)
                        .header(HttpHeaders.ACCEPT_LANGUAGE, "en"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value("Validation failed"))
                .andExpect(jsonPath("$.errors", hasSize(expectedErrors.size())));

        for (String expected : expectedErrors) {
            result.andExpect(jsonPath("$.errors", hasItem(expected)));
        }
    }

    private void stubValidServiceResponses() {
        when(priceService.getLatestPrices(any())).thenReturn(List.of());
        when(priceService.getPage(any(), any(), any(), anyInt(), any(), any()))
                .thenReturn(new PricePageResponse(List.of(), null, 0, false));
        when(priceService.getStatistics(any(), any(), any()))
                .thenReturn(new StatisticsPriceResponse(
                        new SymbolResponse("BTCUSDT"),
                        Instant.parse("2026-01-01T00:00:00Z"),
                        Instant.parse("2026-01-02T00:00:00Z"),
                        BigDecimal.TEN, BigDecimal.ONE, BigDecimal.TEN, 5L));
        when(priceService.getTrend(any(), any(), any(), any()))
                .thenReturn(new PriceTrendResponse(
                        new SymbolResponse("ETHUSDT"),
                        Instant.parse("2026-01-01T00:00:00Z"),
                        Instant.parse("2026-01-02T00:00:00Z"),
                        "SMA",
                        null));
    }

    static Stream<Arguments> validRequests() {
        return Stream.of(
                arguments("GET /prices: valid lowercase symbol with defaults",
                        BASE_PATH, params("symbol", "btcusdt")),
                arguments("GET /prices: boundary min size=1, ASC, valid cursor",
                        BASE_PATH, params("symbol", "BTCUSDT", "size", "1", "direction", "ASC", "cursor", "2026-06-01T00:00:00Z")),
                arguments("GET /prices: cursor equal to from and to boundaries",
                        BASE_PATH, params("symbol", "BTCUSDT", "from", "2026-06-01T00:00:00Z", "to", "2026-06-15T00:00:00Z", "cursor", "2026-06-01T00:00:00Z")),
                arguments("GET /prices: boundary max size=100 and boundary dates",
                        BASE_PATH, params("symbol", "BTCUSDT", "size", "100", "from", "1970-01-01T00:00:00Z", "to", "9999-12-31T23:59:59Z")),
                arguments("GET /prices: empty optional date params default cleanly",
                        BASE_PATH, params("symbol", "BTCUSDT", "from", "", "to", "", "cursor", "")),
                arguments("GET /statistics: valid symbol and range",
                        BASE_PATH + "/statistics", params("symbol", "BTCUSDT", "from", "2026-01-01T00:00:00Z", "to", "2026-01-02T00:00:00Z")),
                arguments("GET /trend: valid symbol without algorithm",
                        BASE_PATH + "/trend", params("symbol", "ETHUSDT")),
                arguments("GET /trend: valid symbol with empty algorithm",
                        BASE_PATH + "/trend", params("symbol", "ETHUSDT", "algorithm", "")),
                arguments("GET /latest: omitted symbols param",
                        BASE_PATH + "/latest", params()),
                arguments("GET /latest: empty symbols param (symbols=)",
                        BASE_PATH + "/latest", params("symbols", "")),
                arguments("GET /latest: multiple valid symbols",
                        BASE_PATH + "/latest", params("symbols", "BTCUSDT", "symbols", "ETHUSDT"))
        );
    }

    static Stream<Arguments> invalidRequests() {
        return Stream.of(
                // GET /api/v1/prices
                arguments("GET /prices: missing symbol",
                        BASE_PATH, params(), List.of("Parameter 'symbol' must not be blank")),
                arguments("GET /prices: empty symbol",
                        BASE_PATH, params("symbol", ""), List.of("Parameter 'symbol' must not be blank")),
                arguments("GET /prices: whitespace symbol",
                        BASE_PATH, params("symbol", "   "), List.of("Parameter 'symbol' must not be blank")),
                arguments("GET /prices: size is zero",
                        BASE_PATH, params("symbol", "BTCUSDT", "size", "0"), List.of("Parameter 'size' must be greater than 0")),
                arguments("GET /prices: size is negative",
                        BASE_PATH, params("symbol", "BTCUSDT", "size", "-5"), List.of("Parameter 'size' must be greater than 0")),
                arguments("GET /prices: size exceeds max 100",
                        BASE_PATH, params("symbol", "BTCUSDT", "size", "101"), List.of("Parameter 'size' must be less than or equal to 100")),
                arguments("GET /prices: size is not a number",
                        BASE_PATH, params("symbol", "BTCUSDT", "size", "invalid_size"), List.of("Parameter 'size' must be of type Integer (got 'invalid_size')")),
                arguments("GET /prices: invalid cursor format",
                        BASE_PATH, params("symbol", "BTCUSDT", "cursor", "not-a-cursor"), List.of("Parameter 'cursor' must be a valid date in ISO-8601 format (got 'not-a-cursor')")),
                arguments("GET /prices: cursor before from",
                        BASE_PATH, params("symbol", "BTCUSDT", "from", "2026-06-01T00:00:00Z", "to", "2026-06-15T00:00:00Z", "cursor", "2026-05-31T23:59:59Z"), List.of("Parameter 'cursor' must be between 'from' and 'to'")),
                arguments("GET /prices: cursor after to",
                        BASE_PATH, params("symbol", "BTCUSDT", "from", "2026-06-01T00:00:00Z", "to", "2026-06-15T00:00:00Z", "cursor", "2026-06-15T00:00:01Z"), List.of("Parameter 'cursor' must be between 'from' and 'to'")),
                arguments("GET /prices: cursor after to with default from",
                        BASE_PATH, params("symbol", "BTCUSDT", "to", "2026-06-15T00:00:00Z", "cursor", "2026-06-20T00:00:00Z"), List.of("Parameter 'cursor' must be between 'from' and 'to'")),
                arguments("GET /prices: invalid sort direction enum",
                        BASE_PATH, params("symbol", "BTCUSDT", "direction", "SIDEWAYS"), List.of("Parameter 'direction' has invalid value 'SIDEWAYS'. Expected one of: [ASC, DESC]")),
                arguments("GET /prices: inverted date range (to < from)",
                        BASE_PATH, params("symbol", "BTCUSDT", "from", "2026-06-15T00:00:00Z", "to", "2026-06-01T00:00:00Z"), List.of("Parameter 'to' must not be before 'from'")),
                arguments("GET /prices: from before min supported date (1970)",
                        BASE_PATH, params("symbol", "BTCUSDT", "from", "1950-01-01T00:00:00Z"),
                        List.of("Parameter 'from' must be between "
                                + DateTimeRange.MIN_SUPPORTED_DATE_STRING + " and " + DateTimeRange.MAX_SUPPORTED_DATE_STRING)),
                arguments("GET /prices: to after max supported date (9999)",
                        BASE_PATH, params("symbol", "BTCUSDT", "to", "+10000-01-01T00:00:00Z"),
                        List.of("Parameter 'to' must be between "
                                + DateTimeRange.MIN_SUPPORTED_DATE_STRING + " and " + DateTimeRange.MAX_SUPPORTED_DATE_STRING)),
                arguments("GET /prices: invalid from date format",
                        BASE_PATH, params("symbol", "BTCUSDT", "from", "not-a-date"), List.of("Parameter 'from' must be a valid date in ISO-8601 format (got 'not-a-date')")),
                arguments("GET /prices: invalid to date format",
                        BASE_PATH, params("symbol", "BTCUSDT", "to", "gibberish"), List.of("Parameter 'to' must be a valid date in ISO-8601 format (got 'gibberish')")),
                arguments("GET /prices: aggregates multiple errors (blank symbol + negative size)",
                        BASE_PATH, params("symbol", "   ", "size", "-10"), List.of("Parameter 'symbol' must not be blank", "Parameter 'size' must be greater than 0")),

                // GET /api/v1/prices/statistics
                arguments("GET /statistics: missing symbol",
                        BASE_PATH + "/statistics", params(), List.of("Parameter 'symbol' must not be blank")),
                arguments("GET /statistics: whitespace symbol",
                        BASE_PATH + "/statistics", params("symbol", "   "), List.of("Parameter 'symbol' must not be blank")),
                arguments("GET /statistics: inverted date range",
                        BASE_PATH + "/statistics", params("symbol", "BTCUSDT", "from", "2026-08-20T00:00:00Z", "to", "2026-08-10T00:00:00Z"), List.of("Parameter 'to' must not be before 'from'")),
                arguments("GET /statistics: invalid from date format",
                        BASE_PATH + "/statistics", params("symbol", "BTCUSDT", "from", "bad-date"), List.of("Parameter 'from' must be a valid date in ISO-8601 format (got 'bad-date')")),

                // GET /api/v1/prices/trend
                arguments("GET /trend: missing symbol",
                        BASE_PATH + "/trend", params(), List.of("Parameter 'symbol' must not be blank")),
                arguments("GET /trend: empty symbol",
                        BASE_PATH + "/trend", params("symbol", ""), List.of("Parameter 'symbol' must not be blank")),
                arguments("GET /trend: inverted date range",
                        BASE_PATH + "/trend", params("symbol", "ETHUSDT", "from", "2026-11-15T00:00:00Z", "to", "2026-11-01T00:00:00Z"), List.of("Parameter 'to' must not be before 'from'")),

                // GET /api/v1/prices/latest
                arguments("GET /latest: symbols list contains empty element",
                        BASE_PATH + "/latest", params("symbols", "BTCUSDT", "symbols", ""), List.of("Parameter 'symbol' must not be blank")),
                arguments("GET /latest: symbols is whitespace only",
                        BASE_PATH + "/latest", params("symbols", "   "), List.of("Parameter 'symbol' must not be blank"))
        );
    }

    private static MultiValueMap<String, String> params(String... keyValues) {
        MultiValueMap<String, String> map = new LinkedMultiValueMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            map.add(keyValues[i], keyValues[i + 1]);
        }
        return map;
    }
}
