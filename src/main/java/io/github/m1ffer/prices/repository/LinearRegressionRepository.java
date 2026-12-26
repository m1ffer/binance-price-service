package io.github.m1ffer.prices.repository;

import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.math.BigDecimal;
import java.time.Instant;

public interface LinearRegressionRepository extends Repository<Price, Long> {
    @Query("""
            SELECT new io.github.m1ffer.prices.repository.LinearRegressionRepository$LinearRegressionResponse(
                        COUNT(p),
                        REGR_SLOPE(p.price, EXTRACT(EPOCH FROM p.fetchedAt)),
                        CAST(AVG(p.price) AS BigDecimal(18, 8)),
                        MIN(p.fetchedAt),
                        MAX(p.fetchedAt)
                    )
                    FROM Price p
                    WHERE p.symbol = :symbol
                      AND (CAST(:from AS Instant) IS NULL OR p.fetchedAt >= :from)
                      AND (CAST(:to AS Instant) IS NULL OR p.fetchedAt <= :to)
            """)
    LinearRegressionResponse calculateLinearRegression(Symbol symbol, Instant from, Instant to);

    record LinearRegressionResponse(
            Long count,
            Double slope,
            BigDecimal average,
            Instant firstDate,
            Instant lastDate
    ) {}
}
