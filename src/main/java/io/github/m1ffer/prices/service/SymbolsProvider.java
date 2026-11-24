package io.github.m1ffer.prices.service;

import io.github.m1ffer.prices.model.Symbol;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

//TODO подумать про DI
@Component
public class SymbolsProvider {
    public Set<Symbol> getAllSymbols() {
        return Set.of();
    }

    public Optional<Symbol> getSymbolByName(String symbolName) {
        return Optional.empty();
    }

    public Set<Symbol> getAllSymbolsByNameIn(Iterable<String> symbolsName) {
        return Set.of();
    }
}
