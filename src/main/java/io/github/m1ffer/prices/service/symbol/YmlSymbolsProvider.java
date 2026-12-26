package io.github.m1ffer.prices.service.symbol;

import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.util.Normalizer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class YmlSymbolsProvider implements SymbolsProvider {
    private final Map<String, Symbol> symbolMap;
    private final Set<Symbol> symbols;

    public YmlSymbolsProvider(@Value("${app.symbols}") List<String> symbols) {
        this.symbolMap = symbols.stream()
                .map(Normalizer::normalizeSymbolName)
                .map(Symbol::new)
                .collect(Collectors.toMap(
                        Symbol::getName,
                        Function.identity()
                ));
        this.symbols = Set.copyOf(symbolMap.values());
    }

    @Override
    public Set<Symbol> getAllSymbols() {
        return symbols;
    }

    @Override
    public Optional<Symbol> findSymbolByName(String symbolName) {
        return Optional.ofNullable(symbolMap.get(Normalizer.normalizeSymbolName(symbolName)));
    }

    @Override
    public Set<Symbol> getAllSymbolsByNameIn(Collection<String> symbolNames) {
        return symbolNames.stream()
                .map(Normalizer::normalizeSymbolName)
                .map(symbolMap::get)
                .filter(Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
    }
}
