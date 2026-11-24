package io.github.m1ffer.prices.service;

import io.github.m1ffer.prices.dto.response.PricePageResponse;
import io.github.m1ffer.prices.dto.response.PriceResponse;
import io.github.m1ffer.prices.dto.response.PriceTrendDetails;
import io.github.m1ffer.prices.dto.response.PriceTrendResponse;
import io.github.m1ffer.prices.dto.response.StatisticsPriceResponse;
import io.github.m1ffer.prices.dto.response.SymbolResponse;
import io.github.m1ffer.prices.exception.AlgorithmNotFoundException;
import io.github.m1ffer.prices.exception.SymbolNotFoundException;
import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.PriceRepository;
import io.github.m1ffer.prices.service.algorithm.Algorithm;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Limit;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PriceService {
    private final PriceRepository repository;
    private final SymbolsProvider symbolsProvider;
    private final AlgorithmsProvider algorithmsProvider;

    public List<SymbolResponse> getAllSymbols() {
        return symbolsProvider.getAllSymbols()
                .stream()
                .map(SymbolResponse::fromSymbol)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PriceResponse> getLatestPrices(Collection<String> symbolNames) {
        Set<Symbol> symbols = findSymbolsByNameOrDefault(symbolNames);
        return repository.getLatestPrice(symbols)
                .stream()
                .map(PriceResponse::fromPrice)
                .toList();
    }

    @Transactional(readOnly = true)
    public PricePageResponse getPage(
            String symbolName,
            Instant from,
            Instant to,
            int size,
            Instant cursor,
            Sort.Direction direction
    ) {
        Symbol symbol = findSymbolByNameOrElseThrow(symbolName);
        Limit limit = Limit.of(size + 1);
        List<Price> page = switch (direction) {
            case ASC -> repository.findPageAsc(symbol, from, to, cursor, limit);
            case DESC -> repository.findPageDesc(symbol, from, to, cursor, limit);
        };
        Instant nextCursor = null;
        boolean hasNext = false;
        if (page.size() == size + 1) {
            page = page.subList(0, size);
            nextCursor = page.getLast().getFetchedAt();
            hasNext = true;
        }
        return PricePageResponse.from(page, nextCursor, page.size(), hasNext);
    }

    @Transactional(readOnly = true)
    public StatisticsPriceResponse getStatistics(String symbolName, Instant from, Instant to) {
        Symbol symbol = findSymbolByNameOrElseThrow(symbolName);
        PriceRepository.StatResp stats = repository.getStatistics(symbol, from, to);
        return StatisticsPriceResponse.from(symbol, from, to, stats);
    }

    @Transactional(readOnly = true)
    public PriceTrendResponse getTrend(String symbolName, Instant from, Instant to, String algorithmName) {
        Symbol symbol = findSymbolByNameOrElseThrow(symbolName);
        Algorithm algorithm = findAlgorithmOrDefault(algorithmName);
        PriceTrendDetails details = algorithm.calculate(symbol, from, to);
        return PriceTrendResponse.fromSymbol(symbol, from, to, algorithm.getName(), details);
    }

    private Symbol findSymbolByNameOrElseThrow(String symbolName) {
        return symbolsProvider.getSymbolByName(symbolName)
                .orElseThrow(() -> SymbolNotFoundException.fromName(symbolName));
    }

    private Algorithm findAlgorithmOrDefault(String algorithmName) {
        if (algorithmName == null || algorithmName.isBlank()) {
            return algorithmsProvider.getDefaultAlgorithm();
        }
        return algorithmsProvider.findAlgorithm(algorithmName)
                .orElseThrow(() -> AlgorithmNotFoundException.fromName(algorithmName));
    }

    private Set<Symbol> findSymbolsByNameOrDefault(Collection<String> symbolNames) {
        if (symbolNames == null || symbolNames.isEmpty()) {
            return symbolsProvider.getAllSymbols();
        }
        Set<String> distinctNames = new HashSet<>(symbolNames);
        Set<Symbol> symbols = symbolsProvider.getAllSymbolsByNameIn(distinctNames);
        if (distinctNames.size() != symbols.size()) {
            Set<String> foundNames = symbols.stream()
                    .map(Symbol::getName)
                    .collect(Collectors.toSet());
            List<String> notFoundNames = distinctNames.stream()
                    .filter(name -> !foundNames.contains(name))
                    .toList();
            throw SymbolNotFoundException.fromNames(notFoundNames);
        }
        return symbols;
    }

    @Transactional
    public void savePrice(BigDecimal price, Instant fetchedAt) {
        // Stub for scheduler
    }
}
