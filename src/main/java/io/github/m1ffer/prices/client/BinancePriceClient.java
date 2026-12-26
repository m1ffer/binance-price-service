package io.github.m1ffer.prices.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.github.m1ffer.prices.client.dto.response.FetchedPriceResponse;
import io.github.m1ffer.prices.client.exception.ApiException;
import io.github.m1ffer.prices.client.exception.RateLimitException;
import io.github.m1ffer.prices.client.exception.TransientException;
import io.github.m1ffer.prices.model.Symbol;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class BinancePriceClient {
    private static final String AVERAGE_PRICE_PATH = "/api/v3/avgPrice";

    private final RestClient binanceClient;
    private final Clock clock;

    public FetchedPriceResponse fetchAveragePrice(Symbol symbol) {
        log.debug("Requesting average price from Binance for symbol: {}", symbol.getName());
        BinanceAveragePriceDto response;
        try {
            response = binanceClient.get()
                .uri(uriBuilder -> uriBuilder.path(AVERAGE_PRICE_PATH)
                    .queryParam("symbol", symbol.getName())
                    .build())
                .retrieve()
                .onStatus(this::isRateLimitError, this::handleRateLimitError)
                .onStatus(HttpStatusCode::is4xxClientError, this::handleClientError)
                .onStatus(HttpStatusCode::is5xxServerError, this::handleServerError)
                .body(BinanceAveragePriceDto.class);
        }
        catch(ResourceAccessException exception) {
            throw new TransientException(
                "Network or timeout error while contacting Binance API: '%s'".formatted(exception.getMessage()),
                exception
            );
        }
        log.debug("Received average price: {} for symbol: {}", response.price(), symbol.getName());
        return new FetchedPriceResponse(response.price(), Instant.now(clock));
    }

    private boolean isRateLimitError(HttpStatusCode statusCode) {
        // По спецификации Binance: HTTP 429 возвращается при превышении rate limit,
        // а HTTP 418 — при IP-бане за продолжение отправки запросов после получения 429.
        return statusCode.isSameCodeAs(HttpStatus.TOO_MANY_REQUESTS)
                || statusCode.isSameCodeAs(HttpStatus.I_AM_A_TEAPOT);
    }

    private void handleRateLimitError(
            HttpRequest request,
            ClientHttpResponse response
    ) throws IOException {
        String rawHeader = response.getHeaders().getFirst(HttpHeaders.RETRY_AFTER);
        Duration retryAfter = rawHeader == null
                ? null
                : Duration.ofSeconds(Long.parseLong(rawHeader));
        throw new RateLimitException(getResponseMessage(response), response.getStatusCode(), retryAfter);
    }

    private void handleClientError(
        HttpRequest request,
        ClientHttpResponse response
    ) throws IOException {
        throw new ApiException(
            "Client error from Binance API: status=%s, body='%s'"
                .formatted(response.getStatusCode(), getResponseMessage(response))
        );
    }

    private void handleServerError(
        HttpRequest request,
        ClientHttpResponse response
    ) throws IOException {
        throw new TransientException(
            "Server error from Binance API: status=%s, body='%s'"
                .formatted(response.getStatusCode(), getResponseMessage(response))
        );
    }

    private static String getResponseMessage(ClientHttpResponse response) throws IOException{
        return new String(response.getBody().readAllBytes(), StandardCharsets.UTF_8);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record BinanceAveragePriceDto(BigDecimal price) {}
}
