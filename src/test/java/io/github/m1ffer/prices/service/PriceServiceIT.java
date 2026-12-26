package io.github.m1ffer.prices.service;

import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.PriceRepository;
import io.github.m1ffer.prices.service.dto.PricePageResponse;
import io.github.m1ffer.prices.service.dto.PriceResponse;
import io.github.m1ffer.prices.service.dto.PriceTrendResponse;
import io.github.m1ffer.prices.service.dto.SimpleTrend;
import io.github.m1ffer.prices.service.dto.SortDirection;
import io.github.m1ffer.prices.service.dto.StatisticsPriceResponse;
import io.github.m1ffer.prices.service.symbol.SymbolsProvider;
import io.github.m1ffer.prices.service.trend.FirstLastAlgorithm;
import io.github.m1ffer.prices.service.trend.LinearRegressionAlgorithm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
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
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
        when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
        when(symbolsProvider.findSymbolByName("ETHUSDT")).thenReturn(Optional.of(ETH));
        when(symbolsProvider.getAllSymbolsByNameIn(List.of("ETHUSDT"))).thenReturn(Set.of(ETH));
        when(symbolsProvider.getAllSymbolsByNameIn(List.of("BTCUSDT", "ETHUSDT"))).thenReturn(Set.of(BTC, ETH));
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
        assertEquals("BTCUSDT", allLatest.get(0).symbol());
        assertEquals(0, new BigDecimal("61500.12345678").compareTo(allLatest.get(0).price()));
        assertEquals(T3, allLatest.get(0).fetchedAt());

        assertEquals("ETHUSDT", allLatest.get(1).symbol());
        assertEquals(0, new BigDecimal("3250.87654321").compareTo(allLatest.get(1).price()));
        assertEquals(TO, allLatest.get(1).fetchedAt());

        List<PriceResponse> filtered = priceService.getLatestPrices(List.of("ETHUSDT"));
        assertEquals(1, filtered.size());
        assertEquals("ETHUSDT", filtered.getFirst().symbol());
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

        PricePageResponse page1 = priceService.getPage("BTCUSDT", FROM, TO, 2, null, SortDirection.DESC);
        assertEquals(2, page1.size());
        assertEquals(2, page1.items().size());
        assertTrue(page1.hasNext());
        assertEquals(TO, page1.items().get(0).fetchedAt());
        assertEquals(T4, page1.items().get(1).fetchedAt());
        assertEquals(T4, page1.nextCursor());

        PricePageResponse page2 = priceService.getPage("BTCUSDT", FROM, TO, 2, page1.nextCursor(), SortDirection.DESC);
        assertEquals(2, page2.size());
        assertEquals(2, page2.items().size());
        assertTrue(page2.hasNext());
        assertEquals(T3, page2.items().get(0).fetchedAt());
        assertEquals(T2, page2.items().get(1).fetchedAt());
        assertEquals(T2, page2.nextCursor());

        PricePageResponse page3 = priceService.getPage("BTCUSDT", FROM, TO, 2, page2.nextCursor(), SortDirection.DESC);
        assertEquals(2, page3.size());
        assertEquals(1, page3.items().size());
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

        PricePageResponse page1 = priceService.getPage("BTCUSDT", FROM, TO, 2, null, SortDirection.ASC);
        assertEquals(List.of(FROM, T2), page1.items().stream().map(PriceResponse::fetchedAt).toList());
        assertEquals(2, page1.size());
        assertTrue(page1.hasNext());
        assertEquals(T2, page1.nextCursor());

        PricePageResponse page2 = priceService.getPage("BTCUSDT", FROM, TO, 2, page1.nextCursor(), SortDirection.ASC);
        assertEquals(List.of(T3, T4), page2.items().stream().map(PriceResponse::fetchedAt).toList());
        assertEquals(2, page2.size());
        assertTrue(page2.hasNext());
        assertEquals(T4, page2.nextCursor());

        PricePageResponse page3 = priceService.getPage("BTCUSDT", FROM, TO, 2, page2.nextCursor(), SortDirection.ASC);
        assertEquals(List.of(TO), page3.items().stream().map(PriceResponse::fetchedAt).toList());
        assertEquals(2, page3.size());
        assertFalse(page3.hasNext());
        assertNull(page3.nextCursor());
    }

    @Test
    @DisplayName("getStatistics should compute accurate average (scale 8), min, max, "
            + "actual dates and count within inclusive range")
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

        assertEquals("BTCUSDT", stats.symbol());
        assertEquals(FROM, stats.firstDate());
        assertEquals(TO, stats.lastDate());
        assertEquals(3L, stats.count());
        assertEquals(0, new BigDecimal("10.00000000").compareTo(stats.min()));
        assertEquals(0, new BigDecimal("11.00000000").compareTo(stats.max()));
        assertEquals(0, new BigDecimal("10.66666667").compareTo(stats.average()));
    }

    @Test
    @DisplayName("getStatistics should return count=0 and null dates/aggregates when range contains no records")
    void shouldReturnZeroCountStatisticsForEmptyRange() {
        repository.save(new Price(BTC, new BigDecimal("60000.00000000"), FROM.minusSeconds(60)));

        StatisticsPriceResponse stats = priceService.getStatistics("BTCUSDT", FROM, TO);

        assertEquals("BTCUSDT", stats.symbol());
        assertEquals(0L, stats.count());
        assertNull(stats.firstDate());
        assertNull(stats.lastDate());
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

        PricePageResponse page1 = priceService.getPage("BTCUSDT", rangeFrom, rangeTo, 1, null, SortDirection.DESC);
        assertEquals(Instant.parse("2026-06-01T10:00:00.123459Z"), page1.nextCursor());
        assertTrue(page1.hasNext());

        PricePageResponse page2 = priceService.getPage(
                "BTCUSDT", rangeFrom, rangeTo, 1, page1.nextCursor(), SortDirection.DESC);
        assertEquals(Instant.parse("2026-06-01T10:00:00.123458Z"), page2.nextCursor());
        assertTrue(page2.hasNext());

        PricePageResponse page3 = priceService.getPage(
                "BTCUSDT", rangeFrom, rangeTo, 1, page2.nextCursor(), SortDirection.DESC);
        assertEquals(Instant.parse("2026-06-01T10:00:00.123457Z"), page3.items().getFirst().fetchedAt());
        assertFalse(page3.hasNext());
        assertNull(page3.nextCursor());
    }

    @Test
    @DisplayName("getTrend with default FIRST_LAST algorithm should work across PostgreSQL "
            + "for UPWARD, DOWNWARD, FLAT, single point, empty and null to")
    void shouldCalculateFirstLastTrendAcrossPostgreSQL() {
        repository.saveAll(List.of(
                new Price(BTC, new BigDecimal("100.00000000"), FROM),
                new Price(BTC, new BigDecimal("200.00000000"), T2),
                new Price(BTC, new BigDecimal("150.00000000"), T3),
                new Price(BTC, new BigDecimal("100.00000000"), T4),
                new Price(BTC, new BigDecimal("90.00000000"), TO),
                new Price(ETH, new BigDecimal("500.00000000"), T2)
        ));

        // UPWARD with null to (100 -> 200 if filtered [FROM, T2])
        PriceTrendResponse upward = priceService.getTrend("BTCUSDT", FROM, T2, null);
        assertEquals("FIRST_LAST", upward.algorithm());
        var upwardDetails = assertInstanceOf(FirstLastAlgorithm.FirstLastTrendDetails.class, upward.details());
        assertEquals(2, upwardDetails.count());
        assertEquals(SimpleTrend.UPWARD, upwardDetails.trend());
        assertEquals(FROM, upwardDetails.firstDate());
        assertEquals(T2, upwardDetails.lastDate());
        assertEquals(0, new BigDecimal("100").compareTo(upwardDetails.first()));
        assertEquals(0, new BigDecimal("200").compareTo(upwardDetails.last()));

        // DOWNWARD with null to (100 -> 90)
        PriceTrendResponse downward = priceService.getTrend("BTCUSDT", FROM, null, null);
        var downwardDetails = assertInstanceOf(FirstLastAlgorithm.FirstLastTrendDetails.class, downward.details());
        assertEquals(2, downwardDetails.count());
        assertEquals(SimpleTrend.DOWNWARD, downwardDetails.trend());
        assertEquals(FROM, downwardDetails.firstDate());
        assertEquals(TO, downwardDetails.lastDate());
        assertEquals(0, new BigDecimal("100").compareTo(downwardDetails.first()));
        assertEquals(0, new BigDecimal("90").compareTo(downwardDetails.last()));

        // FLAT (100 -> 100)
        PriceTrendResponse flat = priceService.getTrend("BTCUSDT", FROM, T4, null);
        var flatDetails = assertInstanceOf(FirstLastAlgorithm.FirstLastTrendDetails.class, flat.details());
        assertEquals(2, flatDetails.count());
        assertEquals(SimpleTrend.FLAT, flatDetails.trend());

        // Single point -> UNKNOWN
        PriceTrendResponse single = priceService.getTrend("ETHUSDT", FROM, TO, null);
        var singleDetails = assertInstanceOf(FirstLastAlgorithm.FirstLastTrendDetails.class, single.details());
        assertEquals(1, singleDetails.count());
        assertEquals(SimpleTrend.UNKNOWN, singleDetails.trend());
        assertEquals(T2, singleDetails.firstDate());
        assertEquals(T2, singleDetails.lastDate());

        // Empty range -> UNKNOWN
        PriceTrendResponse empty = priceService.getTrend("BTCUSDT", TO.plusSeconds(10), TO.plusSeconds(60), null);
        var emptyDetails = assertInstanceOf(FirstLastAlgorithm.FirstLastTrendDetails.class, empty.details());
        assertEquals(0, emptyDetails.count());
        assertEquals(SimpleTrend.UNKNOWN, emptyDetails.trend());
        assertNull(emptyDetails.firstDate());
        assertNull(emptyDetails.lastDate());
    }

    @Test
    @DisplayName("getTrend with linear_regression should execute REGR_SLOPE HQL cleanly across PostgreSQL")
    void shouldCalculateLinearRegressionTrendAcrossPostgreSQL() {
        repository.saveAll(List.of(
                new Price(BTC, new BigDecimal("100.00000000"), FROM),
                new Price(BTC, new BigDecimal("110.00000000"), T2),
                new Price(BTC, new BigDecimal("120.00000000"), T3),
                new Price(ETH, new BigDecimal("200.00000000"), FROM),
                new Price(ETH, new BigDecimal("190.00000000"), T2),
                new Price(ETH, new BigDecimal("180.00000000"), T3)
        ));

        // UPWARD with null to: +20 over avg 110 -> ~18.18%
        PriceTrendResponse up = priceService.getTrend("BTCUSDT", FROM, null, "linear_regression");
        assertEquals("LINEAR_REGRESSION", up.algorithm());
        var upDetails = assertInstanceOf(LinearRegressionAlgorithm.LinearRegressionTrendDetails.class, up.details());
        assertEquals(3, upDetails.count());
        assertEquals(SimpleTrend.UPWARD, upDetails.trend());
        assertEquals(FROM, upDetails.firstDate());
        assertEquals(T3, upDetails.lastDate());
        assertNotNull(upDetails.slope());
        assertTrue(upDetails.slope().compareTo(BigDecimal.ZERO) > 0);
        assertEquals(0, new BigDecimal("18.18").compareTo(upDetails.relativeChangePercent()));

        // DOWNWARD: -20 over avg 190 -> ~-10.53%
        PriceTrendResponse down = priceService.getTrend("ETHUSDT", FROM, T3, "LINEAR_REGRESSION");
        var downDetails = assertInstanceOf(
                LinearRegressionAlgorithm.LinearRegressionTrendDetails.class, down.details());
        assertEquals(3, downDetails.count());
        assertEquals(SimpleTrend.DOWNWARD, downDetails.trend());
        assertTrue(downDetails.slope().compareTo(BigDecimal.ZERO) < 0);
        assertEquals(0, new BigDecimal("-10.53").compareTo(downDetails.relativeChangePercent()));

        // Single point -> UNKNOWN
        PriceTrendResponse single = priceService.getTrend("BTCUSDT", FROM, FROM, "linear_regression");
        var singleDetails = assertInstanceOf(
                LinearRegressionAlgorithm.LinearRegressionTrendDetails.class, single.details());
        assertEquals(1, singleDetails.count());
        assertEquals(SimpleTrend.UNKNOWN, singleDetails.trend());
        assertNull(singleDetails.slope());
        assertNull(singleDetails.relativeChangePercent());
        assertEquals(FROM, singleDetails.firstDate());
        assertEquals(FROM, singleDetails.lastDate());
    }

    @Test
    @DisplayName("getPage and getStatistics should handle null time bounds properly")
    void shouldHandleNullBoundsInPageAndStatistics() {
        repository.saveAll(List.of(
                new Price(BTC, new BigDecimal("100.00000000"), FROM),
                new Price(BTC, new BigDecimal("200.00000000"), T3)
        ));

        PricePageResponse page = priceService.getPage("BTCUSDT", null, null, 20, null, SortDirection.DESC);
        assertEquals(2, page.items().size());
        assertEquals(20, page.size());
        assertEquals(T3, page.items().get(0).fetchedAt());
        assertEquals(FROM, page.items().get(1).fetchedAt());

        StatisticsPriceResponse stats = priceService.getStatistics("BTCUSDT", FROM, null);
        assertEquals(2L, stats.count());
        assertEquals(FROM, stats.firstDate());
        assertEquals(T3, stats.lastDate());
        assertEquals(0, new BigDecimal("150.00000000").compareTo(stats.average()));
    }
}
