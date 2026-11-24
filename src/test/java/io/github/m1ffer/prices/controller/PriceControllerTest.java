package io.github.m1ffer.prices.controller;

import io.github.m1ffer.prices.dto.request.DateTimeRange;
import io.github.m1ffer.prices.dto.response.PricePageResponse;
import io.github.m1ffer.prices.dto.response.PriceResponse;
import io.github.m1ffer.prices.dto.response.SymbolResponse;
import io.github.m1ffer.prices.exception.AlgorithmNotFoundException;
import io.github.m1ffer.prices.exception.GlobalExceptionHandler;
import io.github.m1ffer.prices.exception.SymbolNotFoundException;
import io.github.m1ffer.prices.exception.ValidationExceptionHandler;
import io.github.m1ffer.prices.service.PriceService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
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
    @DisplayName("GET /prices should pass normalized symbol and default pagination/date args and serialize BigDecimal plainly")
    void shouldPassNormalizedArgumentsAndSerializePlainBigDecimal() throws Exception {
        Instant fetchedAt = Instant.parse("2026-06-01T10:00:00Z");
        PriceResponse item = new PriceResponse(
                new SymbolResponse("BTCUSDT"),
                new BigDecimal("1E+6"),
                fetchedAt
        );
        when(priceService.getPage(any(), any(), any(), anyInt(), any(), any()))
                .thenReturn(new PricePageResponse(List.of(item), fetchedAt, 1, false));

        mockMvc.perform(get(BASE_PATH).param("symbol", "  btcusdt "))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("\"price\":1000000")))
                .andExpect(content().string(not(containsString("1E+6"))))
                .andExpect(jsonPath("$.items[0].symbol.name").value("BTCUSDT"))
                .andExpect(jsonPath("$.items[0].fetchedAt").value("2026-06-01T10:00:00Z"))
                .andExpect(jsonPath("$.nextCursor").value("2026-06-01T10:00:00Z"))
                .andExpect(jsonPath("$.hasNext").value(false));

        verify(priceService).getPage(
                "BTCUSDT",
                DateTimeRange.DEFAULT_FROM,
                DateTimeRange.DEFAULT_TO,
                20,
                null,
                Sort.Direction.DESC
        );
    }

    @Test
    @DisplayName("Should return 400 ProblemDetail when SymbolNotFoundException is thrown")
    void shouldReturn400WhenSymbolNotFound() throws Exception {
        when(priceService.getLatestPrices(List.of("DOGEUSDT")))
                .thenThrow(SymbolNotFoundException.fromName("DOGEUSDT"));

        mockMvc.perform(get(BASE_PATH + "/latest").param("symbols", "dogeusdt"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentType(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.title").value("Bad Request"))
                .andExpect(jsonPath("$.detail").value("Unknown symbol: DOGEUSDT"));
    }

    @Test
    @DisplayName("Should return 400 ProblemDetail when AlgorithmNotFoundException is thrown")
    void shouldReturn400WhenAlgorithmNotFound() throws Exception {
        when(priceService.getTrend(any(), any(), any(), any()))
                .thenThrow(AlgorithmNotFoundException.fromName("UNKNOWN_ALGO"));

        mockMvc.perform(get(BASE_PATH + "/trend")
                        .param("symbol", "BTCUSDT")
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
}
