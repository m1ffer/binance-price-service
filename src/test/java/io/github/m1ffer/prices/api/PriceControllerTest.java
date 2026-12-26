package io.github.m1ffer.prices.api;

import io.github.m1ffer.prices.api.advice.GlobalExceptionHandler;
import io.github.m1ffer.prices.api.advice.ValidationExceptionHandler;
import io.github.m1ffer.prices.exception.AlgorithmNotFoundException;
import io.github.m1ffer.prices.exception.SymbolNotFoundException;
import io.github.m1ffer.prices.service.PriceService;
import io.github.m1ffer.prices.service.dto.PricePageResponse;
import io.github.m1ffer.prices.service.dto.PriceResponse;
import io.github.m1ffer.prices.service.dto.SortDirection;
import io.github.m1ffer.prices.service.dto.SymbolResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PriceController.class)
@Import({ValidationExceptionHandler.class, GlobalExceptionHandler.class})
class PriceControllerTest {
    private static final String BASE_PATH = "/api/v1/prices";

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private PriceService priceService;

    @Test
    @DisplayName("GET /symbols should return list of tracked symbols")
    void shouldReturnAllSymbols() throws Exception {
        when(priceService.getAllSymbols()).thenReturn(List.of(
                new SymbolResponse("BTCUSDT"),
                new SymbolResponse("ETHUSDT")
        ));

        mockMvc.perform(get(BASE_PATH + "/symbols"))
                .andExpect(status().isOk())
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].name").value("BTCUSDT"))
                .andExpect(jsonPath("$[1].name").value("ETHUSDT"));

        verify(priceService).getAllSymbols();
    }

    @Test
    @DisplayName("GET /prices should strip query params, truncate Instant to micros, "
            + "parse case-insensitive direction and serialize BigDecimal plainly")
    void shouldPassNormalizedArgumentsAndSerializePlainBigDecimal() throws Exception {
        Instant fetchedAt = Instant.parse("2020-06-01T10:00:00Z");
        PriceResponse item = new PriceResponse(
                "BTCUSDT",
                new BigDecimal("1E+6"),
                fetchedAt
        );
        when(priceService.getPage(any(), any(), any(), anyInt(), any(), any()))
                .thenReturn(new PricePageResponse(List.of(item), fetchedAt, 20, false));

        mockMvc.perform(get(BASE_PATH)
                        .param("symbol", "  btcusdt ")
                        .param("direction", " asc ")
                        .param("from", "2020-06-01T10:00:00.123456789Z"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"price\":1000000")))
                .andExpect(content().string(not(containsString("1E+6"))))
                .andExpect(jsonPath("$.items[0].symbol").value("BTCUSDT"))
                .andExpect(jsonPath("$.items[0].fetchedAt").value("2020-06-01T10:00:00Z"))
                .andExpect(jsonPath("$.nextCursor").value("2020-06-01T10:00:00Z"))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.hasNext").value(false));

        verify(priceService).getPage(
                "btcusdt",
                Instant.parse("2020-06-01T10:00:00.123456Z"),
                null,
                20,
                null,
                SortDirection.ASC
        );
    }

    @Test
    @DisplayName("Should return 400 ProblemDetail when SymbolNotFoundException is thrown")
    void shouldReturn400WhenSymbolNotFound() throws Exception {
        when(priceService.getLatestPrices(List.of("dogeusdt")))
                .thenThrow(SymbolNotFoundException.fromName("dogeusdt"));

        mockMvc.perform(get(BASE_PATH + "/latest").param("symbols", "  dogeusdt "))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value("Unknown symbol: dogeusdt"));
    }

    @Test
    @DisplayName("Should return 400 ProblemDetail when AlgorithmNotFoundException is thrown")
    void shouldReturn400WhenAlgorithmNotFound() throws Exception {
        when(priceService.getTrend(any(), any(), any(), any()))
                .thenThrow(AlgorithmNotFoundException.fromName("UNKNOWN_ALGO"));

        mockMvc.perform(get(BASE_PATH + "/trend")
                        .param("symbol", "BTCUSDT")
                        .param("from", "2020-06-01T00:00:00Z")
                        .param("algorithm", "UNKNOWN_ALGO"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.detail").value("Unknown algorithm: UNKNOWN_ALGO"));
    }

    @Test
    @DisplayName("Should return 500 ProblemDetail without leaking internal message on unhandled exception")
    void shouldReturn500WithoutLeakingDetailsOnUnhandledException() throws Exception {
        when(priceService.getAllSymbols())
                .thenThrow(new RuntimeException("jdbc:postgresql://secret-host:5432/prod password=12345"));

        mockMvc.perform(get(BASE_PATH + "/symbols"))
                .andExpect(status().isInternalServerError())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.detail").value("Unexpected server error"))
                .andExpect(content().string(not(containsString("secret-host"))))
                .andExpect(content().string(not(containsString("password"))));
    }

    @Test
    @DisplayName("Should return 404 ProblemDetail for unknown path")
    void shouldReturn404ProblemDetailForUnknownPath() throws Exception {
        mockMvc.perform(get("/api/v1/nonexistent"))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    @DisplayName("Should return English validation errors even when Accept-Language is ru")
    void shouldReturnEnglishValidationErrorsEvenWithRussianAcceptLanguage() throws Exception {
        mockMvc.perform(get(BASE_PATH).header(HttpHeaders.ACCEPT_LANGUAGE, "ru"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.errors", hasItem("Parameter 'symbol' must not be blank")));
    }
}
