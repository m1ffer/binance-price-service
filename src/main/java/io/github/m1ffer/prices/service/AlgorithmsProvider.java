package io.github.m1ffer.prices.service;

import io.github.m1ffer.prices.service.algorithm.Algorithm;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class AlgorithmsProvider {
    public Optional<Algorithm> findAlgorithm(String algorithmName) {
        return Optional.empty();
    }

    public Algorithm getDefaultAlgorithm() {
        return null;
    }
}
