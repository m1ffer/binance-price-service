package io.github.m1ffer.prices.service;

import io.github.m1ffer.prices.dto.response.PricePageResponse;
import io.github.m1ffer.prices.dto.response.PriceResponse;
import io.github.m1ffer.prices.dto.response.StatisticsPriceResponse;
import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.PriceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.data.domain.Sort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;

@SpringBootTest
@Testcontainers
class PriceServiceIT {

    private static final Symbol BTC = new Symbol("BTCUSDT");
    private static final Symbol ETH = new Symbol("ETHUSDT");
    private static final Symbol UNTRACKED = new Symbol("SOLUSDT");

    private static final Instant FROM = Instant.parse("2026-06-01T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-06-01T10:01:00Z");
    private static final Instant T3 = Instant.parse("2026-06-01T10:02:00Z");
    private static final Instant T4 = Instant.parse("2026-06-01T10:03:00Z");
    private static final Instant TO = Instant.parse("2026-06-01T10:04:00Z");

    @Container
    @ServiceConnection
    static PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:17-alpine");

    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        registry.add("scheduler.enabled", () -> false);
    }

    @Autowired
    private PriceService priceService;

    @Autowired
    private PriceRepository repository;

    @MockitoBean
    private SymbolsProvider symbolsProvider;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        when(symbolsProvider.getAllSymbols()).thenReturn(Set.of(BTC, ETH));
        when(symbolsProvider.getSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
        when(symbolsProvider.getSymbolByName("ETHUSDT")).thenReturn(Optional.of(ETH));
        when(symbolsProvider.getAllSymbolsByNameIn(Set.of("ETHUSDT"))).thenReturn(Set.of(ETH));
        when(symbolsProvider.getAllSymbolsByNameIn(Set.of("BTCUSDT", "ETHUSDT"))).thenReturn(Set.of(BTC, ETH));
    }

    @Test
    @DisplayName("getLatestPrices should return latest price per tracked symbol ordered by symbol name")
    void shouldReturnLatestPricesOrderedDeterministically() {
        repository.saveAll(List.of(
                new Price(BTC, new BigDecimal("60000.00000000"), FROM),
                new Price(BTC, new BigDecimal("61500.12345678"), T3),
                new Price(BTC, new BigDecimal("61000.00000000"), T2),
                new Price(ETH, new BigDecimal("3000.00000000"), FROM),
                new Price(ETH, new BigDecimal("3250.87654321"), TO),
                new Price(UNTRACKED, new BigDecimal("150.00000000"), TO)
        ));

        List<PriceResponse> allLatest = priceService.getLatestPrices(null);

        assertEquals(2, allLatest.size());
        assertEquals("BTCUSDT", allLatest.get(0).symbol().name());
        assertEquals(0, new BigDecimal("61500.12345678").compareTo(allLatest.get(0).price()));
        assertEquals(T3, allLatest.get(0).fetchedAt());

        assertEquals("ETHUSDT", allLatest.get(1).symbol().name());
        assertEquals(0, new BigDecimal("3250.87654321").compareTo(allLatest.get(1).price()));
        assertEquals(TO, allLatest.get(1).fetchedAt());

        List<PriceResponse> filtered = priceService.getLatestPrices(List.of("ETHUSDT"));
        assertEquals(1, filtered.size());
        assertEquals("ETHUSDT", filtered.getFirst().symbol().name());
        assertEquals(0, new BigDecimal("3250.87654321").compareTo(filtered.getFirst().price()));
    }

    @Test
    @DisplayName("getPage DESC should traverse full range across multiple pages without duplicates or boundary leaks")
    void shouldPaginateDescAcrossPages() {
        repository.saveAll(List.of(
                new Price(BTC, new BigDecimal("59000.00000000"), FROM.minusSeconds(1)),
                new Price(BTC, new BigDecimal("60000.00000000"), FROM),
                new Price(BTC, new BigDecimal("60100.00000000"), T2),
                new Price(BTC, new BigDecimal("60200.00000000"), T3),
                new Price(BTC, new BigDecimal("60300.00000000"), T4),
                new Price(BTC, new BigDecimal("60400.00000000"), TO),
                new Price(BTC, new BigDecimal("69999.00000000"), TO.plusSeconds(1)),
                new Price(ETH, new BigDecimal("3000.00000000"), T3)
        ));

        PricePageResponse page1 = priceService.getPage("BTCUSDT", FROM, TO, 2, null, Sort.Direction.DESC);
        assertEquals(2, page1.size());
        assertTrue(page1.hasNext());
        assertEquals(TO, page1.items().get(0).fetchedAt());
        assertEquals(T4, page1.items().get(1).fetchedAt());
        assertEquals(T4, page1.nextCursor());

        PricePageResponse page2 = priceService.getPage("BTCUSDT", FROM, TO, 2, page1.nextCursor(), Sort.Direction.DESC);
        assertEquals(2, page2.size());
        assertTrue(page2.hasNext());
        assertEquals(T3, page2.items().get(0).fetchedAt());
        assertEquals(T2, page2.items().get(1).fetchedAt());
        assertEquals(T2, page2.nextCursor());

        PricePageResponse page3 = priceService.getPage("BTCUSDT", FROM, TO, 2, page2.nextCursor(), Sort.Direction.DESC);
        assertEquals(1, page3.size());
        assertFalse(page3.hasNext());
        assertNull(page3.nextCursor());
        assertEquals(FROM, page3.items().getFirst().fetchedAt());
    }

    @Test
    @DisplayName("getPage ASC should traverse full range across multiple pages in chronological order")
    void shouldPaginateAscAcrossPages() {
        repository.saveAll(List.of(
                new Price(BTC, new BigDecimal("60000.00000000"), FROM),
                new Price(BTC, new BigDecimal("60100.00000000"), T2),
                new Price(BTC, new BigDecimal("60200.00000000"), T3),
                new Price(BTC, new BigDecimal("60300.00000000"), T4),
                new Price(BTC, new BigDecimal("60400.00000000"), TO)
        ));

        PricePageResponse page1 = priceService.getPage("BTCUSDT", FROM, TO, 2, null, Sort.Direction.ASC);
        assertEquals(List.of(FROM, T2), page1.items().stream().map(PriceResponse::fetchedAt).toList());
        assertTrue(page1.hasNext());
        assertEquals(T2, page1.nextCursor());

        PricePageResponse page2 = priceService.getPage("BTCUSDT", FROM, TO, 2, page1.nextCursor(), Sort.Direction.ASC);
        assertEquals(List.of(T3, T4), page2.items().stream().map(PriceResponse::fetchedAt).toList());
        assertTrue(page2.hasNext());
        assertEquals(T4, page2.nextCursor());

        PricePageResponse page3 = priceService.getPage("BTCUSDT", FROM, TO, 2, page2.nextCursor(), Sort.Direction.ASC);
        assertEquals(List.of(TO), page3.items().stream().map(PriceResponse::fetchedAt).toList());
        assertFalse(page3.hasNext());
        assertNull(page3.nextCursor());
    }

    @Test
    @DisplayName("getStatistics should compute accurate average (scale 8), min, max and count within inclusive range")
    void shouldCalculateStatisticsWithinRange() {
        repository.saveAll(List.of(
                new Price(BTC, new BigDecimal("1.00000000"), FROM.minusSeconds(10)),
                new Price(BTC, new BigDecimal("10.00000000"), FROM),
                new Price(BTC, new BigDecimal("11.00000000"), T2),
                new Price(BTC, new BigDecimal("11.00000000"), TO),
                new Price(BTC, new BigDecimal("999.00000000"), TO.plusSeconds(10)),
                new Price(ETH, new BigDecimal("500.00000000"), T2)
        ));

        StatisticsPriceResponse stats = priceService.getStatistics("BTCUSDT", FROM, TO);

        assertEquals("BTCUSDT", stats.symbol().name());
        assertEquals(FROM, stats.from());
        assertEquals(TO, stats.to());
        assertEquals(3L, stats.count());
        assertEquals(0, new BigDecimal("10.00000000").compareTo(stats.min()));
        assertEquals(0, new BigDecimal("11.00000000").compareTo(stats.max()));
        assertEquals(0, new BigDecimal("10.66666667").compareTo(stats.average()));
    }

    @Test
    @DisplayName("getStatistics should return count=0 and null aggregates when range contains no records")
    void shouldReturnZeroCountStatisticsForEmptyRange() {
        repository.save(new Price(BTC, new BigDecimal("60000.00000000"), FROM.minusSeconds(60)));

        StatisticsPriceResponse stats = priceService.getStatistics("BTCUSDT", FROM, TO);

        assertEquals("BTCUSDT", stats.symbol().name());
        assertEquals(0L, stats.count());
        assertNull(stats.average());
        assertNull(stats.min());
        assertNull(stats.max());
    }

    @Test
    @DisplayName("getPage should preserve microsecond TIMESTAMPTZ cursor precision across PostgreSQL round-trips")
    void shouldPreserveMicrosecondCursorPrecisionAcrossPostgresRoundTrip() {
        Instant t1 = Instant.parse("2026-06-01T10:00:00.123456700Z"); // rounds to .123457Z
        Instant t2 = Instant.parse("2026-06-01T10:00:00.123458200Z"); // rounds to .123458Z
        Instant t3 = Instant.parse("2026-06-01T10:00:00.123459000Z"); // .123459Z
        Instant rangeFrom = Instant.parse("2026-06-01T10:00:00Z");
        Instant rangeTo = Instant.parse("2026-06-01T10:00:01Z");

        repository.saveAll(List.of(
                new Price(BTC, new BigDecimal("60000.00000000"), t1),
                new Price(BTC, new BigDecimal("60100.00000000"), t2),
                new Price(BTC, new BigDecimal("60200.00000000"), t3)
        ));

        PricePageResponse page1 = priceService.getPage("BTCUSDT", rangeFrom, rangeTo, 1, null, Sort.Direction.DESC);
        assertEquals(Instant.parse("2026-06-01T10:00:00.123459Z"), page1.nextCursor());
        assertTrue(page1.hasNext());

        PricePageResponse page2 = priceService.getPage("BTCUSDT", rangeFrom, rangeTo, 1, page1.nextCursor(), Sort.Direction.DESC);
        assertEquals(Instant.parse("2026-06-01T10:00:00.123458Z"), page2.nextCursor());
        assertTrue(page2.hasNext());

        PricePageResponse page3 = priceService.getPage("BTCUSDT", rangeFrom, rangeTo, 1, page2.nextCursor(), Sort.Direction.DESC);
        assertEquals(Instant.parse("2026-06-01T10:00:00.123457Z"), page3.items().getFirst().fetchedAt());
        assertFalse(page3.hasNext());
        assertNull(page3.nextCursor());
    }
}
