package io.github.m1ffer.prices.service.symbol;

import io.github.m1ffer.prices.model.Symbol;

import java.util.Collection;
import java.util.Optional;
import java.util.Set;

public interface SymbolsProvider {
    Set<Symbol> getAllSymbols();

    Optional<Symbol> findSymbolByName(String symbolName);

    Set<Symbol> getAllSymbolsByNameIn(Collection<String> symbolNames);
}
