package io.github.m1ffer.prices.service.trend;

import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.FirstLastRepository;
import io.github.m1ffer.prices.service.dto.SimpleTrend;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FirstLastAlgorithmTest {
    private static final Symbol BTC = new Symbol("BTCUSDT");
    private static final Instant T1 = Instant.parse("2026-06-01T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-06-01T11:00:00Z");

    @Mock
    private FirstLastRepository repository;

    @InjectMocks
    private FirstLastAlgorithm algorithm;

    @Test
    void shouldReturnUnknownWithoutSecondQueryWhenEmpty() {
        when(repository.findFirst(BTC, T1, T2)).thenReturn(Optional.empty());

        var details = (FirstLastAlgorithm.FirstLastTrendDetails) algorithm.calculate(BTC, T1, T2);

        assertEquals(0, details.count());
        assertEquals(SimpleTrend.UNKNOWN, details.trend());
        assertNull(details.firstDate());
        assertNull(details.lastDate());
        assertNull(details.first());
        assertNull(details.last());
        verify(repository).findFirst(BTC, T1, T2);
        verifyNoMoreInteractions(repository);
    }

    @Test
    void shouldReturnUnknownWhenOnlyOneRecordExists() {
        Price only = new Price(BTC, new BigDecimal("100.00000000"), T1);
        Price copy = new Price(BTC, new BigDecimal("100.00000000"), T1);
        when(repository.findFirst(BTC, T1, T2)).thenReturn(Optional.of(only));
        when(repository.findLast(BTC, T1, T2)).thenReturn(Optional.of(copy));

        var details = (FirstLastAlgorithm.FirstLastTrendDetails) algorithm.calculate(BTC, T1, T2);

        assertEquals(1, details.count());
        assertEquals(SimpleTrend.UNKNOWN, details.trend());
        assertEquals(T1, details.firstDate());
        assertEquals(T1, details.lastDate());
    }

    @Test
    void shouldDetectUpwardDownwardAndFlat() {
        Price p100 = new Price(BTC, new BigDecimal("100.00000000"), T1);
        Price p120 = new Price(BTC, new BigDecimal("120.00000000"), T2);
        Price p80 = new Price(BTC, new BigDecimal("80.00000000"), T2);
        Price p100Late = new Price(BTC, new BigDecimal("100.00000000"), T2);

        when(repository.findFirst(BTC, T1, T2)).thenReturn(Optional.of(p100));
        when(repository.findLast(BTC, T1, T2)).thenReturn(Optional.of(p120));
        var up = (FirstLastAlgorithm.FirstLastTrendDetails) algorithm.calculate(BTC, T1, T2);
        assertEquals(2, up.count());
        assertEquals(SimpleTrend.UPWARD, up.trend());
        assertEquals(T1, up.firstDate());
        assertEquals(T2, up.lastDate());

        when(repository.findLast(BTC, T1, T2)).thenReturn(Optional.of(p80));
        var down = (FirstLastAlgorithm.FirstLastTrendDetails) algorithm.calculate(BTC, T1, T2);
        assertEquals(SimpleTrend.DOWNWARD, down.trend());

        when(repository.findLast(BTC, T1, T2)).thenReturn(Optional.of(p100Late));
        var flat = (FirstLastAlgorithm.FirstLastTrendDetails) algorithm.calculate(BTC, T1, T2);
        assertEquals(SimpleTrend.FLAT, flat.trend());
    }

    @Test
    void shouldThrowIllegalStateExceptionWhenLastIsMissingDespiteFirstExisting() {
        Price first = new Price(BTC, new BigDecimal("100.00000000"), T1);
        when(repository.findFirst(BTC, T1, T2)).thenReturn(Optional.of(first));
        when(repository.findLast(BTC, T1, T2)).thenReturn(Optional.empty());

        assertThrows(IllegalStateException.class, () -> algorithm.calculate(BTC, T1, T2));
    }
}
