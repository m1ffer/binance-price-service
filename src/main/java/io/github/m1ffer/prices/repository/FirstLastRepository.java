package io.github.m1ffer.prices.repository;

import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.time.Instant;
import java.util.Optional;

public interface FirstLastRepository extends Repository<Price, Long> {
    @Query("""
            SELECT p FROM Price p
            WHERE p.symbol = :symbol
              AND (CAST(:from AS Instant) IS NULL OR p.fetchedAt >= :from)
              AND (CAST(:to AS Instant) IS NULL OR p.fetchedAt <= :to)
            ORDER BY p.fetchedAt ASC
            LIMIT 1
            """)
    Optional<Price> findFirst(Symbol symbol, Instant from, Instant to);

    @Query("""
            SELECT p FROM Price p
            WHERE p.symbol = :symbol
              AND (CAST(:from AS Instant) IS NULL OR p.fetchedAt >= :from)
              AND (CAST(:to AS Instant) IS NULL OR p.fetchedAt <= :to)
            ORDER BY p.fetchedAt DESC
            LIMIT 1
            """)
    Optional<Price> findLast(Symbol symbol, Instant from, Instant to);
}
