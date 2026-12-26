package io.github.m1ffer.prices.service.trend;

import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.service.dto.PriceTrendDetails;
import io.github.m1ffer.prices.util.Normalizer;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class AlgorithmsProvider {
    private final Map<String, Algorithm> algorithmMap;

    public AlgorithmsProvider(List<Algorithm> algorithms) {
        this.algorithmMap = algorithms.stream()
                .map(NormalizedAlgorithm::fromAlgorithm)
                .collect(Collectors.toMap(
                        NormalizedAlgorithm::getName,
                        Function.identity()
                ));
    }

    public Optional<Algorithm> findAlgorithm(String algorithmName) {
        return Optional.ofNullable(
                algorithmMap.get(Normalizer.normalizeAlgorithmName(algorithmName))
        );
    }

    private record NormalizedAlgorithm(String name, Algorithm delegate) implements Algorithm {
        private NormalizedAlgorithm {
            name = Normalizer.normalizeAlgorithmName(name);
        }

        public static NormalizedAlgorithm fromAlgorithm(Algorithm algorithm) {
            return new NormalizedAlgorithm(algorithm.getName(), algorithm);
        }

        @Override
        public PriceTrendDetails calculate(Symbol symbol, Instant from, Instant to) {
            return delegate.calculate(symbol, from, to);
        }

        @Override
        public String getName() {
            return name;
        }
    }
}
