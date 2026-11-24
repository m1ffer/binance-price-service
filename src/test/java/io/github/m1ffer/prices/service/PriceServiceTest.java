package io.github.m1ffer.prices.service;

import io.github.m1ffer.prices.dto.response.PricePageResponse;
import io.github.m1ffer.prices.dto.response.PriceResponse;
import io.github.m1ffer.prices.dto.response.StatisticsPriceResponse;
import io.github.m1ffer.prices.dto.response.SymbolResponse;
import io.github.m1ffer.prices.exception.SymbolNotFoundException;
import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.PriceRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;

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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PriceServiceTest {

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

    @InjectMocks
    private PriceService priceService;

    @Nested
    @DisplayName("getAllSymbols")
    class GetAllSymbolsTests {

        @Test
        @DisplayName("Should return mapped SymbolResponse list for all tracked symbols")
        void shouldReturnAllTrackedSymbols() {
            when(symbolsProvider.getAllSymbols()).thenReturn(Set.of(BTC, ETH));

            List<SymbolResponse> result = priceService.getAllSymbols();

            assertEquals(2, result.size());
            assertTrue(result.containsAll(List.of(
                    new SymbolResponse("BTCUSDT"),
                    new SymbolResponse("ETHUSDT")
            )));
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
            when(repository.getLatestPrice(allSymbols)).thenReturn(List.of(btcPrice, ethPrice));

            List<PriceResponse> result = priceService.getLatestPrices(null);

            assertEquals(2, result.size());
            assertEquals(PriceResponse.fromPrice(btcPrice), result.get(0));
            assertEquals(PriceResponse.fromPrice(ethPrice), result.get(1));
            verify(symbolsProvider, never()).getAllSymbolsByNameIn(any());
        }

        @Test
        @DisplayName("Should fetch prices for all tracked symbols when symbolNames is empty")
        void shouldFetchAllWhenSymbolNamesIsEmpty() {
            Set<Symbol> allSymbols = Set.of(BTC);
            Price btcPrice = new Price(BTC, new BigDecimal("60000.00000000"), T1);
            when(symbolsProvider.getAllSymbols()).thenReturn(allSymbols);
            when(repository.getLatestPrice(allSymbols)).thenReturn(List.of(btcPrice));

            List<PriceResponse> result = priceService.getLatestPrices(List.of());

            assertEquals(1, result.size());
            assertEquals("BTCUSDT", result.getFirst().symbol().name());
            verify(symbolsProvider, never()).getAllSymbolsByNameIn(any());
        }

        @Test
        @DisplayName("Should deduplicate valid symbol names and return prices")
        void shouldDeduplicateValidSymbolNames() {
            Set<String> expectedLookup = Set.of("BTCUSDT", "ETHUSDT");
            Set<Symbol> found = Set.of(BTC, ETH);
            Price btcPrice = new Price(BTC, new BigDecimal("60123.45000000"), T1);
            Price ethPrice = new Price(ETH, new BigDecimal("3012.34000000"), T1);
            when(symbolsProvider.getAllSymbolsByNameIn(expectedLookup)).thenReturn(found);
            when(repository.getLatestPrice(found)).thenReturn(List.of(btcPrice, ethPrice));

            List<PriceResponse> result = priceService.getLatestPrices(List.of("BTCUSDT", "BTCUSDT", "ETHUSDT"));

            assertEquals(2, result.size());
            verify(symbolsProvider).getAllSymbolsByNameIn(expectedLookup);
            verify(repository).getLatestPrice(found);
        }

        @Test
        @DisplayName("Should return empty list when tracked symbols have no prices yet in DB")
        void shouldReturnEmptyListWhenDbHasNoPrices() {
            Set<Symbol> found = Set.of(BTC);
            when(symbolsProvider.getAllSymbolsByNameIn(Set.of("BTCUSDT"))).thenReturn(found);
            when(repository.getLatestPrice(found)).thenReturn(List.of());

            List<PriceResponse> result = priceService.getLatestPrices(List.of("BTCUSDT"));

            assertTrue(result.isEmpty());
        }

        @Test
        @DisplayName("Should throw SymbolNotFoundException when single symbol is unknown")
        void shouldThrowWhenSingleSymbolUnknown() {
            when(symbolsProvider.getAllSymbolsByNameIn(Set.of("BTCUSDT", "DOGEUSDT")))
                    .thenReturn(Set.of(BTC));

            SymbolNotFoundException ex = assertThrows(SymbolNotFoundException.class,
                    () -> priceService.getLatestPrices(List.of("BTCUSDT", "DOGEUSDT")));

            assertEquals("Unknown symbol: DOGEUSDT", ex.getMessage());
            verifyNoInteractions(repository);
        }

        @Test
        @DisplayName("Should throw SymbolNotFoundException with all missing names when multiple symbols are unknown")
        void shouldThrowWhenMultipleSymbolsUnknown() {
            when(symbolsProvider.getAllSymbolsByNameIn(Set.of("FOO", "BAR")))
                    .thenReturn(Set.of());

            SymbolNotFoundException ex = assertThrows(SymbolNotFoundException.class,
                    () -> priceService.getLatestPrices(List.of("FOO", "BAR", "FOO")));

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
            when(symbolsProvider.getSymbolByName("UNKNOWN")).thenReturn(Optional.empty());

            SymbolNotFoundException ex = assertThrows(SymbolNotFoundException.class,
                    () -> priceService.getPage("UNKNOWN", FROM, TO, 20, null, Sort.Direction.DESC));

            assertEquals("Unknown symbol: UNKNOWN", ex.getMessage());
            verifyNoInteractions(repository);
        }

        @Test
        @DisplayName("Should return empty page with hasNext=false when no records found")
        void shouldReturnEmptyPageWhenNoRecords() {
            when(symbolsProvider.getSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageDesc(BTC, FROM, TO, null, Limit.of(21))).thenReturn(List.of());

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 20, null, Sort.Direction.DESC);

            assertTrue(result.items().isEmpty());
            assertNull(result.nextCursor());
            assertEquals(0, result.size());
            assertFalse(result.hasNext());
        }

        @Test
        @DisplayName("Should return full page without nextCursor when records count equals requested size")
        void shouldReturnExactPageWithoutNextCursor() {
            Price p1 = new Price(BTC, new BigDecimal("60000.00000000"), T2);
            Price p2 = new Price(BTC, new BigDecimal("59900.00000000"), T1);
            when(symbolsProvider.getSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageDesc(BTC, FROM, TO, null, Limit.of(3))).thenReturn(List.of(p1, p2));

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 2, null, Sort.Direction.DESC);

            assertEquals(2, result.items().size());
            assertEquals(2, result.size());
            assertNull(result.nextCursor());
            assertFalse(result.hasNext());
            verify(repository, never()).findPageAsc(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Should trim extra element and set nextCursor when DESC page has more records")
        void shouldPaginateDescWithNextCursor() {
            Price p3 = new Price(BTC, new BigDecimal("60200.00000000"), T3);
            Price p2 = new Price(BTC, new BigDecimal("60100.00000000"), T2);
            Price p1 = new Price(BTC, new BigDecimal("60000.00000000"), T1);
            when(symbolsProvider.getSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageDesc(BTC, FROM, TO, T3, Limit.of(3))).thenReturn(List.of(p3, p2, p1));

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 2, T3, Sort.Direction.DESC);

            assertEquals(2, result.items().size());
            assertEquals(2, result.size());
            assertTrue(result.hasNext());
            assertEquals(p2.getFetchedAt(), result.nextCursor());
            assertEquals(PriceResponse.fromPrice(p3), result.items().get(0));
            assertEquals(PriceResponse.fromPrice(p2), result.items().get(1));
        }

        @Test
        @DisplayName("Should query ASC without cursor and return partial page with hasNext=false")
        void shouldReturnPartialAscPageWithoutCursor() {
            Price p1 = new Price(BTC, new BigDecimal("60000.00000000"), T1);
            Price p2 = new Price(BTC, new BigDecimal("60100.00000000"), T2);
            when(symbolsProvider.getSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageAsc(BTC, FROM, TO, null, Limit.of(6))).thenReturn(List.of(p1, p2));

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 5, null, Sort.Direction.ASC);

            assertEquals(2, result.items().size());
            assertEquals(2, result.size());
            assertNull(result.nextCursor());
            assertFalse(result.hasNext());
            assertEquals(PriceResponse.fromPrice(p1), result.items().get(0));
            assertEquals(PriceResponse.fromPrice(p2), result.items().get(1));
            verify(repository, never()).findPageDesc(any(), any(), any(), any(), any());
        }

        @Test
        @DisplayName("Should query ASC and handle boundary size=1 with hasNext=true")
        void shouldPaginateAscWithBoundarySizeOne() {
            Price p1 = new Price(BTC, new BigDecimal("60000.00000000"), T1);
            Price p2 = new Price(BTC, new BigDecimal("60100.00000000"), T2);
            when(symbolsProvider.getSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.findPageAsc(BTC, FROM, TO, T1, Limit.of(2))).thenReturn(List.of(p1, p2));

            PricePageResponse result = priceService.getPage("BTCUSDT", FROM, TO, 1, T1, Sort.Direction.ASC);

            assertEquals(1, result.items().size());
            assertEquals(1, result.size());
            assertTrue(result.hasNext());
            assertEquals(p1.getFetchedAt(), result.nextCursor());
            assertEquals(PriceResponse.fromPrice(p1), result.items().getFirst());
            verify(repository, never()).findPageDesc(any(), any(), any(), any(), any());
        }
    }

    @Nested
    @DisplayName("getStatistics")
    class GetStatisticsTests {

        @Test
        @DisplayName("Should throw SymbolNotFoundException when symbol does not exist")
        void shouldThrowWhenSymbolUnknown() {
            when(symbolsProvider.getSymbolByName("UNKNOWN")).thenReturn(Optional.empty());

            SymbolNotFoundException ex = assertThrows(SymbolNotFoundException.class,
                    () -> priceService.getStatistics("UNKNOWN", FROM, TO));

            assertEquals("Unknown symbol: UNKNOWN", ex.getMessage());
            verifyNoInteractions(repository);
        }

        @Test
        @DisplayName("Should return mapped StatisticsPriceResponse when records exist in range")
        void shouldReturnStatisticsWhenDataExists() {
            PriceRepository.StatResp stats = new PriceRepository.StatResp(
                    new BigDecimal("60050.12345678"),
                    new BigDecimal("59000.00000000"),
                    new BigDecimal("61500.00000000"),
                    42L
            );
            when(symbolsProvider.getSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.getStatistics(BTC, FROM, TO)).thenReturn(stats);

            StatisticsPriceResponse result = priceService.getStatistics("BTCUSDT", FROM, TO);

            assertEquals(new SymbolResponse("BTCUSDT"), result.symbol());
            assertEquals(FROM, result.from());
            assertEquals(TO, result.to());
            assertEquals(stats.average(), result.average());
            assertEquals(stats.min(), result.min());
            assertEquals(stats.max(), result.max());
            assertEquals(42L, result.count());
        }

        @Test
        @DisplayName("Should return zero count with null aggregates when no records in range")
        void shouldReturnZeroCountStatisticsWhenRangeIsEmpty() {
            PriceRepository.StatResp emptyStats = new PriceRepository.StatResp(null, null, null, 0L);
            when(symbolsProvider.getSymbolByName("BTCUSDT")).thenReturn(Optional.of(BTC));
            when(repository.getStatistics(BTC, FROM, TO)).thenReturn(emptyStats);

            StatisticsPriceResponse result = priceService.getStatistics("BTCUSDT", FROM, TO);

            assertEquals(new SymbolResponse("BTCUSDT"), result.symbol());
            assertEquals(0L, result.count());
            assertNull(result.average());
            assertNull(result.min());
            assertNull(result.max());
        }
    }
}
