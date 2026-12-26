package io.github.m1ffer.prices.service;

import io.github.m1ffer.prices.exception.AlgorithmNotFoundException;
import io.github.m1ffer.prices.exception.SymbolNotFoundException;
import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.PriceRepository;
import io.github.m1ffer.prices.service.dto.PricePageResponse;
import io.github.m1ffer.prices.service.dto.PriceResponse;
import io.github.m1ffer.prices.service.dto.PriceTrendDetails;
import io.github.m1ffer.prices.service.dto.PriceTrendResponse;
import io.github.m1ffer.prices.service.dto.SimpleTrend;
import io.github.m1ffer.prices.service.dto.SortDirection;
import io.github.m1ffer.prices.service.dto.StatisticsPriceResponse;
import io.github.m1ffer.prices.service.dto.SymbolResponse;
import io.github.m1ffer.prices.service.symbol.SymbolsProvider;
import io.github.m1ffer.prices.service.trend.Algorithm;
import io.github.m1ffer.prices.service.trend.AlgorithmsProvider;
import io.github.m1ffer.prices.service.trend.FirstLastAlgorithm;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PriceServiceTest {
    private static final String DEFAULT_ALGO_NAME = "first_last";
    private static final Symbol BTC = new Symbol("BTCUSDT");
    private static final Symbol ETH = new Symbol("ETHUSDT");
    private static final Instant T1 = Instant.parse("2026-06-01T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-06-01T10:01:00Z");
    private static final Instant T3 = Instant.parse("2026-06-01T10:02:00Z");
    private static final Instant FROM = Instant.parse("2026-06-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-06-02T00:00:00Z");

    @Mock
    private PriceRepository repository;

    @Mock
    private SymbolsProvider symbolsProvider;

    @Mock
    private AlgorithmsProvider algorithmsProvider;

    @Mock
    private Algorithm defaultAlgorithm;

    private PriceService priceService;

    @BeforeEach
    void setUp() {
        when(algorithmsProvider.findAlgorithm(DEFAULT_ALGO_NAME)).thenReturn(Optional.of(defaultAlgorithm));
        priceService = new PriceService(repository, symbolsProvider, algorithmsProvider, DEFAULT_ALGO_NAME);
    }

    @Test
    @DisplayName("Constructor should throw AlgorithmNotFoundException when default algorithm is missing")
    void shouldThrowWhenDefaultAlgorithmMissing() {
        when(algorithmsProvider.findAlgorithm("missing_algo")).thenReturn(Optional.empty());

        assertThrows(AlgorithmNotFoundException.class,
                () -> new PriceService(repository, symbolsProvider, algorithmsProvider, "missing_algo"));
    }

    @Nested
    @DisplayName("getAllSymbols")
    class GetAllSymbolsTests {
        @Test
        @DisplayName("Should return sorted SymbolResponse list for all tracked symbols")
        void shouldReturnAllTrackedSymbols() {
            when(symbolsProvider.getAllSymbols()).thenReturn(Set.of(ETH, BTC));

            List<SymbolResponse> result = priceService.getAllSymbols();

            assertEquals(List.of(
                    new SymbolResponse("BTCUSDT"),
                    new SymbolResponse("ETHUSDT")
            ), result);
            verifyNoInteractions(repository);
        }

        @Test
        @DisplayName("Should return empty list when no symbols are tracked")
        void shouldReturnEmptyListWhenNoSymbolsTracked() {
            when(symbolsProvider.getAllSymbols()).thenReturn(Set.of());

            List<SymbolResponse> result = priceService.getAllSymbols();

            assertTrue(result.isEmpty());
            verifyNoInteractions(repository);
        }
    }

    @Nested
    @DisplayName("getLatestPrices")
    class GetLatestPricesTests {
        @Test
        @DisplayName("Should fetch prices for all tracked symbols when symbolNames is null")
        void shouldFetchAllWhenSymbolNamesIsNull() {
            Set<Symbol> allSymbols = Set.of(BTC, ETH);
            Price btcPrice = new Price(BTC, new BigDecimal("60000.00000000"), T1);
            Price ethPrice = new Price(ETH, new BigDecimal("3000.00000000"), T2);
            when(symbolsProvider.getAllSymbols()).thenReturn(allSymbols);
            when(repository.findLatestPrices(allSymbols)).thenReturn(List.of(btcPrice, ethPrice));

            List<PriceResponse> result = priceService.getLatestPrices(null);

            assertEquals(2, result.size());
            assertEquals(PriceResponseMapper.toPriceResponse(btcPrice), result.get(0));
            assertEquals(PriceResponseMapper.toPriceResponse(ethPrice), result.get(1));
            verify(symbolsProvider, never()).getAllSymbolsByNameIn(any());
        }

        @Test
        @DisplayName("Should fetch prices for all tracked symbols when symbolNames is empty")
        void shouldFetchAllWhenSymbolNamesIsEmpty() {
            Set<Symbol> allSymbols = Set.of(BTC);
            Price btcPrice = new Price(BTC, new BigDecimal("60000.00000000"), T1);
            when(symbolsProvider.getAllSymbols()).thenReturn(allSymbols);
            when(repository.findLatestPrices(allSymbols)).thenReturn(List.of(btcPrice));

            List<PriceResponse> result = priceService.getLatestPrices(List.of());

            assertEquals(1, result.size());
            assertEquals("BTCUSDT", result.getFirst().symbol());
            verify(symbolsProvider, never()).getAllSymbolsByNameIn(any());
        }

        @Test
        @DisplayName("Should handle duplicate valid symbol names across cases without false error")
        void shouldDeduplicateValidSymbolNames() {
            List<String> input = List.of("BTCUSDT", "btcusdt", "ETHUSDT");
            Set<Symbol> found = Set.of(BTC, ETH);
            Price btcPrice = new Price(BTC, new BigDecimal("60123.45000000"), T1);
            Price ethPrice = new Price(ETH, new BigDecimal("3012.34000000"), T1);
            when(symbolsProvider.getAllSymbolsByNameIn(input)).thenReturn(found);
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(symbolsProvider.findSymbolByName("btcusdt")).thenReturn(Optional.of(BTC));
            when(symbolsProvider.findSymbolByName("ETHUSDT")).thenReturn(Optional.of(ETH));
            when(repository.findLatestPrices(found)).thenReturn(List.of(btcPrice, ethPrice));

            List<PriceResponse> result = priceService.getLatestPrices(input);

            assertEquals(2, result.size());
            verify(symbolsProvider).getAllSymbolsByNameIn(input);
            verify(repository).findLatestPrices(found);
        }

        @Test
        @DisplayName("Should return empty list when tracked symbols have no prices yet in DB")
        void shouldReturnEmptyListWhenDbHasNoPrices() {
            List<String> input = List.of("BTCUSDT");
            Set<Symbol> found = Set.of(BTC);
            when(symbolsProvider.getAllSymbolsByNameIn(input)).thenReturn(found);
            when(repository.findLatestPrices(found)).thenReturn(List.of());

            List<PriceResponse> result = priceService.getLatestPrices(input);

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("Should throw SymbolNotFoundException when single symbol is unknown")
        void shouldThrowWhenSingleSymbolUnknown() {
            List<String> input = List.of("BTCUSDT", "DOGEUSDT");
            when(symbolsProvider.getAllSymbolsByNameIn(input)).thenReturn(Set.of(BTC));
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(symbolsProvider.findSymbolByName("DOGEUSDT")).thenReturn(Optional.empty());

            SymbolNotFoundException ex = assertThrows(SymbolNotFoundException.class,
                    () -> priceService.getLatestPrices(input));

            assertEquals("Unknown symbol: DOGEUSDT", ex.getMessage());
            verifyNoInteractions(repository);
        }

        @Test
        @DisplayName("Should throw SymbolNotFoundException with missing names when multiple symbols are unknown")
        void shouldThrowWhenMultipleSymbolsUnknown() {
            List<String> input = List.of("FOO", "BAR");
            when(symbolsProvider.getAllSymbolsByNameIn(input)).thenReturn(Set.of());
            when(symbolsProvider.findSymbolByName("FOO")).thenReturn(Optional.empty());
            when(symbolsProvider.findSymbolByName("BAR")).thenReturn(Optional.empty());

            SymbolNotFoundException ex = assertThrows(SymbolNotFoundException.class,
                    () -> priceService.getLatestPrices(input));

            assertTrue(ex.getMessage().startsWith("Unknown symbols:"));
            assertTrue(ex.getMessage().contains("FOO"));
            assertTrue(ex.getMessage().contains("BAR"));
            verifyNoInteractions(repository);
        }
    }

    @Nested
    @DisplayName("getPage")
    class GetPageTests {
        @Test
        @DisplayName("Should throw SymbolNotFoundException when symbol does not exist")
        void shouldThrowWhenSymbolUnknown() {
            when(symbolsProvider.findSymbolByName("UNKNOWN")).thenReturn(Optional.empty());

            SymbolNotFoundException ex = assertThrows(SymbolNotFoundException.class,
                    () -> priceService.getPage("UNKNOWN", FROM, TO, 20, null, SortDirection.DESC));

            assertEquals("Unknown symbol: UNKNOWN", ex.getMessage());
            verifyNoInteractions(repository);
        }

        @Test
        @DisplayName("Should return empty page with requested size and hasNext=false when no records found")
        void shouldReturnEmptyPageWhenNoRecords() {
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageDesc(BTC, FROM, TO, null, 21)).thenReturn(List.of());

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 20, null, SortDirection.DESC);

            assertTrue(result.items().isEmpty());
            assertNull(result.nextCursor());
            assertEquals(20, result.size());
            assertFalse(result.hasNext());
        }

        @Test
        @DisplayName("Should return full page without nextCursor when records count equals requested size")
        void shouldReturnExactPageWithoutNextCursor() {
            Price p1 = new Price(BTC, new BigDecimal("60000.00000000"), T2);
            Price p2 = new Price(BTC, new BigDecimal("59900.00000000"), T1);
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageDesc(BTC, FROM, TO, null, 3)).thenReturn(List.of(p1, p2));

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 2, null, SortDirection.DESC);

            assertEquals(2, result.items().size());
            assertEquals(2, result.size());
            assertNull(result.nextCursor());
            assertFalse(result.hasNext());
            verify(repository, never()).findPageAsc(any(), any(), any(), any(), any(Integer.class));
        }

        @Test
        @DisplayName("Should trim extra element and set nextCursor when DESC page has more records")
        void shouldPaginateDescWithNextCursor() {
            Price p3 = new Price(BTC, new BigDecimal("60200.00000000"), T3);
            Price p2 = new Price(BTC, new BigDecimal("60100.00000000"), T2);
            Price p1 = new Price(BTC, new BigDecimal("60000.00000000"), T1);
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageDesc(BTC, FROM, TO, T3, 3)).thenReturn(List.of(p3, p2, p1));

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 2, T3, SortDirection.DESC);

            assertEquals(2, result.items().size());
            assertEquals(2, result.size());
            assertTrue(result.hasNext());
            assertEquals(p2.getFetchedAt(), result.nextCursor());
            assertEquals(PriceResponseMapper.toPriceResponse(p3), result.items().get(0));
            assertEquals(PriceResponseMapper.toPriceResponse(p2), result.items().get(1));
        }

        @Test
        @DisplayName("Should query ASC without cursor and return partial page with requested size and hasNext=false")
        void shouldReturnPartialAscPageWithoutCursor() {
            Price p1 = new Price(BTC, new BigDecimal("60000.00000000"), T1);
            Price p2 = new Price(BTC, new BigDecimal("60100.00000000"), T2);
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageAsc(BTC, FROM, TO, null, 6)).thenReturn(List.of(p1, p2));

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 5, null, SortDirection.ASC);

            assertEquals(2, result.items().size());
            assertEquals(5, result.size());
            assertNull(result.nextCursor());
            assertFalse(result.hasNext());
            assertEquals(PriceResponseMapper.toPriceResponse(p1), result.items().get(0));
            assertEquals(PriceResponseMapper.toPriceResponse(p2), result.items().get(1));
            verify(repository, never()).findPageDesc(any(), any(), any(), any(), any(Integer.class));
        }

        @Test
        @DisplayName("Should query ASC and handle boundary size=1 with hasNext=true")
        void shouldPaginateAscWithBoundarySizeOne() {
            Price p1 = new Price(BTC, new BigDecimal("60000.00000000"), T1);
            Price p2 = new Price(BTC, new BigDecimal("60100.00000000"), T2);
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageAsc(BTC, FROM, TO, T1, 2)).thenReturn(List.of(p1, p2));

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 1, T1, SortDirection.ASC);

            assertEquals(1, result.items().size());
            assertEquals(1, result.size());
            assertTrue(result.hasNext());
            assertEquals(p1.getFetchedAt(), result.nextCursor());
            assertEquals(PriceResponseMapper.toPriceResponse(p1), result.items().getFirst());
            verify(repository, never()).findPageDesc(any(), any(), any(), any(), any(Integer.class));
        }
    }

    @Nested
    @DisplayName("getStatistics")
    class GetStatisticsTests {
        @Test
        @DisplayName("Should throw SymbolNotFoundException when symbol does not exist")
        void shouldThrowWhenSymbolUnknown() {
            when(symbolsProvider.findSymbolByName("UNKNOWN")).thenReturn(Optional.empty());

            SymbolNotFoundException ex = assertThrows(SymbolNotFoundException.class,
                    () -> priceService.getStatistics("UNKNOWN", FROM, TO));

            assertEquals("Unknown symbol: UNKNOWN", ex.getMessage());
            verifyNoInteractions(repository);
        }

        @Test
        @DisplayName("Should return mapped StatisticsPriceResponse with actual firstDate/lastDate when records exist")
        void shouldReturnStatisticsWhenDataExists() {
            PriceRepository.StatisticsResponse stats = new PriceRepository.StatisticsResponse(
                    new BigDecimal("60050.12345678"),
                    new BigDecimal("59000.00000000"),
                    new BigDecimal("61500.00000000"),
                    T1,
                    T3,
                    42L
            );
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.getStatistics(BTC, FROM, TO)).thenReturn(stats);

            StatisticsPriceResponse result = priceService.getStatistics("BTCUSDT", FROM, TO);

            assertEquals("BTCUSDT", result.symbol());
            assertEquals(T1, result.firstDate());
            assertEquals(T3, result.lastDate());
            assertEquals(stats.average(), result.average());
            assertEquals(stats.min(), result.min());
            assertEquals(stats.max(), result.max());
            assertEquals(42L, result.count());
        }

        @Test
        @DisplayName("Should return zero count with null dates and aggregates when no records in range")
        void shouldReturnZeroCountStatisticsWhenRangeIsEmpty() {
            PriceRepository.StatisticsResponse emptyStats =
                    new PriceRepository.StatisticsResponse(null, null, null, null, null, 0L);
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.getStatistics(BTC, FROM, TO)).thenReturn(emptyStats);

            StatisticsPriceResponse result = priceService.getStatistics("BTCUSDT", FROM, TO);

            assertEquals("BTCUSDT", result.symbol());
            assertEquals(0L, result.count());
            assertNull(result.firstDate());
            assertNull(result.lastDate());
            assertNull(result.average());
            assertNull(result.min());
            assertNull(result.max());
        }
    }

    @Nested
    @DisplayName("getTrend")
    class GetTrendTests {
        @Test
        @DisplayName("Should use default algorithm when algorithmName is null or blank")
        void shouldUseDefaultAlgorithmWhenNullOrBlank() {
            PriceTrendDetails details = new FirstLastAlgorithm.FirstLastTrendDetails(
                    2, SimpleTrend.UPWARD, T1, T2, new BigDecimal("100"), new BigDecimal("110"));
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(defaultAlgorithm.getName()).thenReturn("FIRST_LAST");
            when(defaultAlgorithm.calculate(BTC, FROM, TO)).thenReturn(details);

            PriceTrendResponse fromNull = priceService.getTrend("BTCUSDT", FROM, TO, null);
            PriceTrendResponse fromBlank = priceService.getTrend("BTCUSDT", FROM, TO, "   ");

            assertEquals(new PriceTrendResponse("BTCUSDT", "FIRST_LAST", details), fromNull);
            assertEquals(new PriceTrendResponse("BTCUSDT", "FIRST_LAST", details), fromBlank);
        }

        @Test
        @DisplayName("Should use explicit algorithm when algorithmName is provided")
        void shouldUseExplicitAlgorithm() {
            Algorithm customAlgo = mock(Algorithm.class);
            PriceTrendDetails details = new FirstLastAlgorithm.FirstLastTrendDetails(
                    0, SimpleTrend.UNKNOWN, null, null, null, null);
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(algorithmsProvider.findAlgorithm("linear_regression")).thenReturn(Optional.of(customAlgo));
            when(customAlgo.getName()).thenReturn("LINEAR_REGRESSION");
            when(customAlgo.calculate(BTC, FROM, TO)).thenReturn(details);

            PriceTrendResponse result = priceService.getTrend("BTCUSDT", FROM, TO, "linear_regression");

            assertEquals(new PriceTrendResponse("BTCUSDT", "LINEAR_REGRESSION", details), result);
        }

        @Test
        @DisplayName("Should throw SymbolNotFoundException when symbol does not exist")
        void shouldThrowWhenSymbolUnknown() {
            when(symbolsProvider.findSymbolByName("UNKNOWN")).thenReturn(Optional.empty());

            assertThrows(SymbolNotFoundException.class,
                    () -> priceService.getTrend("UNKNOWN", FROM, TO, null));
            verifyNoInteractions(defaultAlgorithm);
        }

        @Test
        @DisplayName("Should throw AlgorithmNotFoundException when explicit algorithm does not exist")
        void shouldThrowWhenAlgorithmUnknown() {
            when(symbolsProvider.findSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(algorithmsProvider.findAlgorithm("UNKNOWN")).thenReturn(Optional.empty());

            AlgorithmNotFoundException ex = assertThrows(AlgorithmNotFoundException.class,
                    () -> priceService.getTrend("BTCUSDT", FROM, TO, "UNKNOWN"));

            assertEquals("Unknown algorithm: UNKNOWN", ex.getMessage());
        }
    }
}
