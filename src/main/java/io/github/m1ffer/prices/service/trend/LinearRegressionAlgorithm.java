package io.github.m1ffer.prices.service.trend;

import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.LinearRegressionRepository;
import io.github.m1ffer.prices.service.dto.PriceTrendDetails;
import io.github.m1ffer.prices.service.dto.SimpleTrend;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;

@Component
@RequiredArgsConstructor
public class LinearRegressionAlgorithm implements Algorithm {
    public static final String NAME = "linear_regression";
    public static final BigDecimal PRECISION_PERCENT = new BigDecimal("0.1");

    private final LinearRegressionRepository repository;

    @Override
    @Transactional(readOnly = true)
    public PriceTrendDetails calculate(Symbol symbol, Instant from, Instant to) {
        LinearRegressionRepository.LinearRegressionResponse regression =
                repository.calculateLinearRegression(symbol, from, to);
        if (regression.slope() == null) {
            return new LinearRegressionTrendDetails(regression.count(), SimpleTrend.UNKNOWN,
                    regression.firstDate(), regression.lastDate(), null, null);
        }
        BigDecimal slope = BigDecimal.valueOf(regression.slope());
        Duration duration = Duration.between(regression.firstDate(), regression.lastDate());
        BigDecimal durationSeconds = BigDecimal.valueOf(duration.getSeconds())
                .add(BigDecimal.valueOf(duration.getNano(), 9));
        BigDecimal relativeChangePercent = slope
                .multiply(durationSeconds)
                .multiply(BigDecimal.valueOf(100))
                .divide(regression.average(), PRECISION_PERCENT.scale() + 1, RoundingMode.HALF_UP);
        SimpleTrend trend = resolveTrend(slope, relativeChangePercent);
        return new LinearRegressionTrendDetails(regression.count(), trend,
                regression.firstDate(), regression.lastDate(), slope, relativeChangePercent);
    }

    @Override
    public String getName() {
        return NAME;
    }

    private SimpleTrend resolveTrend(BigDecimal slope, BigDecimal relativeChangePercent) {
        if (relativeChangePercent.abs().compareTo(PRECISION_PERCENT) <= 0) {
            return SimpleTrend.FLAT;
        }
        return slope.signum() < 0 ? SimpleTrend.DOWNWARD : SimpleTrend.UPWARD;
    }

    public record LinearRegressionTrendDetails(
            long count,
            SimpleTrend trend,
            Instant firstDate,
            Instant lastDate,
            BigDecimal slope,
            BigDecimal relativeChangePercent
    ) implements PriceTrendDetails {}
}
