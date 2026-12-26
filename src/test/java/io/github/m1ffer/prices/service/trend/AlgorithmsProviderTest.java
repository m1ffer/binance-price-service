package io.github.m1ffer.prices.service.trend;

import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.service.dto.PriceTrendDetails;
import io.github.m1ffer.prices.service.dto.SimpleTrend;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AlgorithmsProviderTest {
    @Test
    void shouldNormalizeAlgorithmNameAndDelegateCalculate() {
        Algorithm delegate = mock(Algorithm.class);
        Symbol btc = new Symbol("BTCUSDT");
        Instant from = Instant.parse("2026-06-01T00:00:00Z");
        Instant to = Instant.parse("2026-06-02T00:00:00Z");
        PriceTrendDetails expected = new FirstLastAlgorithm.FirstLastTrendDetails(
                0, SimpleTrend.UNKNOWN, null, null, null, null);
        when(delegate.getName()).thenReturn("  first_last ");
        when(delegate.calculate(btc, from, to)).thenReturn(expected);

        AlgorithmsProvider provider = new AlgorithmsProvider(List.of(delegate));

        Optional<Algorithm> found = provider.findAlgorithm("  First_Last ");
        assertTrue(found.isPresent());
        assertEquals("FIRST_LAST", found.get().getName());
        assertSame(expected, found.get().calculate(btc, from, to));
    }

    @Test
    void shouldReturnEmptyForUnknownAlgorithm() {
        AlgorithmsProvider provider = new AlgorithmsProvider(List.of());

        assertTrue(provider.findAlgorithm("UNKNOWN").isEmpty());
        assertTrue(provider.findAlgorithm(null).isEmpty());
    }
}
