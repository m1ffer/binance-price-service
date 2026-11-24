package io.github.m1ffer.prices.repository;

import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Set;

public interface PriceRepository extends JpaRepository<Price, Long> {
    //TODO подумать про оптимизацию
    @Query("""
        SELECT p FROM Price p
        WHERE p.symbol IN (:symbols)
          AND p.fetchedAt = (
              SELECT MAX(p2.fetchedAt)
              FROM Price p2
              WHERE p2.symbol = p.symbol
          )
        ORDER BY p.symbol.name
        """)
    List<Price> getLatestPrice(Set<Symbol> symbols);


    @Query("""
            SELECT new io.github.m1ffer.prices.repository.PriceRepository$StatResp(
                CAST(AVG(p.price) AS BigDecimal(18, 8)),
                MIN(p.price),
                MAX(p.price),
                COUNT(p)
            )
            FROM Price p
            WHERE p.symbol = :symbol
                AND p.fetchedAt >= :from
                AND p.fetchedAt <= :to
            """)
    StatResp getStatistics(Symbol symbol, Instant from, Instant to);

    @Query("""
           SELECT p FROM Price p
           WHERE p.symbol = :symbol AND
           p.fetchedAt >= :from AND
           p.fetchedAt <= :to AND
           (CAST(:cursor AS Instant) IS NULL OR p.fetchedAt > :cursor)
           ORDER BY p.fetchedAt ASC
           """)
    List<Price> findPageAsc(Symbol symbol, Instant from, Instant to, Instant cursor, Limit limit);

    @Query("""
           SELECT p FROM Price p
           WHERE p.symbol = :symbol AND
           p.fetchedAt >= :from AND
           p.fetchedAt <= :to AND
           (CAST(:cursor AS Instant) IS NULL OR p.fetchedAt < :cursor)
           ORDER BY p.fetchedAt DESC
           """)
    List<Price> findPageDesc(Symbol symbol, Instant from, Instant to, Instant cursor, Limit limit);

    record StatResp(
            BigDecimal average,
            BigDecimal min,
            BigDecimal max,
            Long count
    ) {}
}
