package io.github.m1ffer.prices.client;

import com.github.tomakehurst.wiremock.junit5.WireMockExtension;
import io.github.m1ffer.prices.client.dto.response.FetchedPriceResponse;
import io.github.m1ffer.prices.client.exception.ApiException;
import io.github.m1ffer.prices.client.exception.RateLimitException;
import io.github.m1ffer.prices.client.exception.TransientException;
import io.github.m1ffer.prices.client.fixture.BinanceFixtures;
import io.github.m1ffer.prices.model.Symbol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BinancePriceClientTest {
    private static final Symbol BTC = new Symbol("BTCUSDT");
    private static final Symbol ETH = new Symbol("ETHUSDT");
    private static final BigDecimal BTC_PRICE = new BigDecimal("50000.12345678");
    private static final BigDecimal ETH_PRICE = new BigDecimal("3000.87654321");
    private static final int MINS = 5;
    private static final long CLOSE_TIME = 1L;
    private static final long RETRY_AFTER = 60L;
    private static final long BANNED_UNTIL = 1L;
    private static final Instant FETCHED_AT = Instant.parse("2026-01-01T12:00:00Z");
    private static final Clock CLOCK = Clock.fixed(FETCHED_AT, ZoneOffset.UTC);

    @RegisterExtension
    static WireMockExtension wireMock = WireMockExtension.newInstance()
            .options(wireMockConfig().dynamicPort())
            .build();

    private BinancePriceClient client;

    @BeforeEach
    void setUp() {
        RestClient restClient = RestClient.builder()
                .requestFactory(new JdkClientHttpRequestFactory())
                .baseUrl(wireMock.baseUrl())
                .build();
        client = new BinancePriceClient(restClient, CLOCK);
    }

    @Test
    void fetchAveragePriceSuccess() {
        BinanceFixtures.stubAvgPrice(wireMock, BTC.getName(), MINS, BTC_PRICE, CLOSE_TIME);

        FetchedPriceResponse response = client.fetchAveragePrice(BTC);

        assertNotNull(response);
        assertEquals(BTC_PRICE, response.price());
        assertEquals(FETCHED_AT, response.fetchedAt());
    }

    @Test
    void fetchAveragePriceMultipleSymbols() {
        BinanceFixtures.stubAvgPrice(wireMock, BTC.getName(), MINS, BTC_PRICE, CLOSE_TIME);
        BinanceFixtures.stubAvgPrice(wireMock, ETH.getName(), MINS, ETH_PRICE, CLOSE_TIME);

        FetchedPriceResponse btcResponse = client.fetchAveragePrice(BTC);
        FetchedPriceResponse ethResponse = client.fetchAveragePrice(ETH);

        assertEquals(BTC_PRICE, btcResponse.price());
        assertEquals(FETCHED_AT, btcResponse.fetchedAt());
        assertEquals(ETH_PRICE, ethResponse.price());
        assertEquals(FETCHED_AT, ethResponse.fetchedAt());
    }

    @Test
    void fetchAveragePriceRateLimitExceeded() {
        BinanceFixtures.stubRateLimit(wireMock, BTC.getName(), RETRY_AFTER);

        RateLimitException exception = assertThrows(
                RateLimitException.class, () -> client.fetchAveragePrice(BTC));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatusCode());
        assertEquals(BinanceFixtures.rateLimitJson(), exception.getMessage());
        assertTrue(exception.getRetryAfter().isPresent());
        assertEquals(Duration.ofSeconds(RETRY_AFTER), exception.getRetryAfter().get());
    }

    @Test
    void fetchAveragePriceRateLimitWithoutRetryAfter() {
        BinanceFixtures.stubRateLimitWithoutRetryAfter(wireMock, BTC.getName());

        RateLimitException exception = assertThrows(
                RateLimitException.class, () -> client.fetchAveragePrice(BTC));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, exception.getStatusCode());
        assertEquals(BinanceFixtures.rateLimitJson(), exception.getMessage());
        assertTrue(exception.getRetryAfter().isEmpty());
    }

    @Test
    void fetchAveragePriceTeapotRateLimit() {
        BinanceFixtures.stubIpBanned(wireMock, BTC.getName(), RETRY_AFTER, BANNED_UNTIL);

        RateLimitException exception = assertThrows(
                RateLimitException.class, () -> client.fetchAveragePrice(BTC));

        assertEquals(HttpStatus.I_AM_A_TEAPOT, exception.getStatusCode());
        assertEquals(BinanceFixtures.ipBannedJson(BANNED_UNTIL), exception.getMessage());
        assertTrue(exception.getRetryAfter().isPresent());
        assertEquals(Duration.ofSeconds(RETRY_AFTER), exception.getRetryAfter().get());
    }

    @Test
    void fetchAveragePriceClientErrorThrowsApiException() {
        String body = "{\"code\":-1121,\"msg\":\"Invalid symbol.\"}";
        BinanceFixtures.stubError(wireMock, BTC.getName(), HttpStatus.BAD_REQUEST, body);

        ApiException exception = assertThrows(
                ApiException.class, () -> client.fetchAveragePrice(BTC));

        assertTrue(exception.getMessage().contains("400"));
        assertTrue(exception.getMessage().contains(body));
    }

    @Test
    void fetchAveragePriceServerErrorThrowsTransientException() {
        String body = "{\"code\":-1001,\"msg\":\"Internal error.\"}";
        BinanceFixtures.stubError(wireMock, BTC.getName(), HttpStatus.SERVICE_UNAVAILABLE, body);

        TransientException exception = assertThrows(
                TransientException.class, () -> client.fetchAveragePrice(BTC));

        assertTrue(exception.getMessage().contains("503"));
        assertTrue(exception.getMessage().contains(body));
    }

    @Test
    void fetchAveragePriceTimeoutThrowsTransientException() {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory();
        requestFactory.setReadTimeout(Duration.ofMillis(100));
        RestClient shortTimeoutRestClient = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(wireMock.baseUrl())
                .build();
        BinancePriceClient shortTimeoutClient = new BinancePriceClient(shortTimeoutRestClient, CLOCK);
        BinanceFixtures.stubDelayedResponse(wireMock, BTC.getName(), 500);

        TransientException exception = assertThrows(
                TransientException.class, () -> shortTimeoutClient.fetchAveragePrice(BTC));

        assertInstanceOf(ResourceAccessException.class, exception.getCause());
    }
}
