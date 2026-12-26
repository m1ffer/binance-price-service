package io.github.m1ffer.prices.service.trend;

import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.LinearRegressionRepository;
import io.github.m1ffer.prices.service.dto.SimpleTrend;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LinearRegressionAlgorithmTest {
    private static final Symbol BTC = new Symbol("BTCUSDT");
    private static final Instant T1 = Instant.parse("2026-06-01T10:00:00Z");
    private static final Instant T2 = Instant.parse("2026-06-01T10:01:40Z"); // +100s

    @Mock
    private LinearRegressionRepository repository;

    @InjectMocks
    private LinearRegressionAlgorithm algorithm;

    @Test
    void shouldReturnUnknownWhenSlopeIsNull() {
        when(repository.calculateLinearRegression(BTC, T1, T2))
                .thenReturn(new LinearRegressionRepository.LinearRegressionResponse(
                        1L, null, new BigDecimal("100"), T1, T1));

        var details = (LinearRegressionAlgorithm.LinearRegressionTrendDetails) algorithm.calculate(BTC, T1, T2);

        assertEquals(1L, details.count());
        assertEquals(SimpleTrend.UNKNOWN, details.trend());
        assertEquals(T1, details.firstDate());
        assertEquals(T1, details.lastDate());
        assertNull(details.slope());
        assertNull(details.relativeChangePercent());
    }

    @Test
    void shouldReturnUpwardWithPositivePercentAndScaleTwo() {
        // slope=0.1, duration=100s, avg=100 -> 10.00%
        when(repository.calculateLinearRegression(BTC, T1, T2))
                .thenReturn(new LinearRegressionRepository.LinearRegressionResponse(
                        3L, 0.1, new BigDecimal("100"), T1, T2));

        var details = (LinearRegressionAlgorithm.LinearRegressionTrendDetails) algorithm.calculate(BTC, T1, T2);

        assertEquals(SimpleTrend.UPWARD, details.trend());
        assertEquals(new BigDecimal("10.00"), details.relativeChangePercent());
        assertEquals(2, details.relativeChangePercent().scale());
    }

    @Test
    void shouldReturnDownwardWithNegativePercent() {
        // slope=-0.05, duration=100s, avg=100 -> -5.00%
        when(repository.calculateLinearRegression(BTC, T1, T2))
                .thenReturn(new LinearRegressionRepository.LinearRegressionResponse(
                        3L, -0.05, new BigDecimal("100"), T1, T2));

        var details = (LinearRegressionAlgorithm.LinearRegressionTrendDetails) algorithm.calculate(BTC, T1, T2);

        assertEquals(SimpleTrend.DOWNWARD, details.trend());
        assertEquals(new BigDecimal("-5.00"), details.relativeChangePercent());
    }

    @Test
    void shouldReturnFlatWithinPrecisionThresholdAndHandleNegativeZero() {
        // slope=0.001, duration=100s, avg=100 -> 0.10% == PRECISION_PERCENT (FLAT)
        when(repository.calculateLinearRegression(BTC, T1, T2))
                .thenReturn(new LinearRegressionRepository.LinearRegressionResponse(
                        3L, 0.001, new BigDecimal("100"), T1, T2));
        var boundaryFlat = (LinearRegressionAlgorithm.LinearRegressionTrendDetails) algorithm.calculate(BTC, T1, T2);
        assertEquals(SimpleTrend.FLAT, boundaryFlat.trend());
        assertEquals(new BigDecimal("0.10"), boundaryFlat.relativeChangePercent());

        // -0.0 slope -> FLAT
        when(repository.calculateLinearRegression(BTC, T1, T2))
                .thenReturn(new LinearRegressionRepository.LinearRegressionResponse(
                        3L, -0.0, new BigDecimal("100"), T1, T2));
        var negZero = (LinearRegressionAlgorithm.LinearRegressionTrendDetails) algorithm.calculate(BTC, T1, T2);
        assertEquals(SimpleTrend.FLAT, negZero.trend());
    }

    @Test
    void shouldPreserveSubSecondDurationPrecision() {
        Instant subEnd = Instant.parse("2026-06-01T10:00:00.500000Z"); // +0.5s
        // slope=2.0, duration=0.5s, avg=100 -> 1.00%
        when(repository.calculateLinearRegression(BTC, T1, subEnd))
                .thenReturn(new LinearRegressionRepository.LinearRegressionResponse(
                        2L, 2.0, new BigDecimal("100"), T1, subEnd));

        var details = (LinearRegressionAlgorithm.LinearRegressionTrendDetails) algorithm.calculate(BTC, T1, subEnd);

        assertEquals(SimpleTrend.UPWARD, details.trend());
        assertEquals(new BigDecimal("1.00"), details.relativeChangePercent());
    }
}
