package io.github.m1ffer.prices.service;

import io.github.m1ffer.prices.exception.AlgorithmNotFoundException;
import io.github.m1ffer.prices.exception.SymbolNotFoundException;
import io.github.m1ffer.prices.model.Price;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.repository.PriceRepository;
import io.github.m1ffer.prices.service.dto.PricePageResponse;
import io.github.m1ffer.prices.service.dto.PriceResponse;
import io.github.m1ffer.prices.service.dto.PriceTrendDetails;
import io.github.m1ffer.prices.service.dto.PriceTrendResponse;
import io.github.m1ffer.prices.service.dto.SortDirection;
import io.github.m1ffer.prices.service.dto.StatisticsPriceResponse;
import io.github.m1ffer.prices.service.dto.SymbolResponse;
import io.github.m1ffer.prices.service.symbol.SymbolsProvider;
import io.github.m1ffer.prices.service.trend.Algorithm;
import io.github.m1ffer.prices.service.trend.AlgorithmsProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Slf4j
@Service
public class PriceService {
    private final PriceRepository repository;
    private final SymbolsProvider symbolsProvider;
    private final AlgorithmsProvider algorithmsProvider;
    private final Algorithm defaultAlgorithm;

    public PriceService(
            PriceRepository repository,
            SymbolsProvider symbolsProvider,
            AlgorithmsProvider algorithmsProvider,
            @Value("${app.trend.default-algorithm}") String defaultAlgorithmName
    ) {
        this.repository = repository;
        this.symbolsProvider = symbolsProvider;
        this.algorithmsProvider = algorithmsProvider;
        this.defaultAlgorithm = algorithmsProvider.findAlgorithm(defaultAlgorithmName)
                .orElseThrow(() -> AlgorithmNotFoundException.fromName(defaultAlgorithmName));
    }

    public List<SymbolResponse> getAllSymbols() {
        return symbolsProvider.getAllSymbols()
                .stream()
                .sorted(Comparator.comparing(Symbol::getName))
                .map(PriceResponseMapper::toSymbolResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<PriceResponse> getLatestPrices(Collection<String> symbolNames) {
        Set<Symbol> symbols = findSymbolsByNameOrDefault(symbolNames);
        return repository.findLatestPrices(symbols)
                .stream()
                .map(PriceResponseMapper::toPriceResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public PricePageResponse getPage(
            String symbolName,
            Instant from,
            Instant to,
            int size,
            Instant cursor,
            SortDirection direction
    ) {
        Symbol symbol = findSymbolByNameOrElseThrow(symbolName);
        int limit = size + 1;
        List<Price> page = switch (direction) {
            case ASC -> repository.findPageAsc(symbol, from, to, cursor, limit);
            case DESC -> repository.findPageDesc(symbol, from, to, cursor, limit);
        };
        boolean hasNext = page.size() == limit;
        List<Price> items = hasNext ? page.subList(0, size) : page;
        Instant nextCursor = hasNext ? items.getLast().getFetchedAt() : null;
        return PriceResponseMapper.toPricePageResponse(items, nextCursor, size, hasNext);
    }

    @Transactional(readOnly = true)
    public StatisticsPriceResponse getStatistics(String symbolName, Instant from, Instant to) {
        Symbol symbol = findSymbolByNameOrElseThrow(symbolName);
        PriceRepository.StatisticsResponse stats = repository.getStatistics(symbol, from, to);
        return PriceResponseMapper.toStatisticsPriceResponse(symbol, stats);
    }

    public PriceTrendResponse getTrend(String symbolName, Instant from, Instant to, String algorithmName) {
        Symbol symbol = findSymbolByNameOrElseThrow(symbolName);
        Algorithm algorithm = findAlgorithmOrDefault(algorithmName);
        PriceTrendDetails details = algorithm.calculate(symbol, from, to);
        return PriceResponseMapper.toPriceTrendResponse(symbol, algorithm.getName(), details);
    }

    @Transactional
    public void savePrice(Symbol symbol, BigDecimal price, Instant fetchedAt) {
        repository.save(new Price(symbol, price, fetchedAt));
    }

    private Symbol findSymbolByNameOrElseThrow(String symbolName) {
        return symbolsProvider.findSymbolByName(symbolName)
                .orElseThrow(() -> SymbolNotFoundException.fromName(symbolName));
    }

    private Algorithm findAlgorithmOrDefault(String algorithmName) {
        if (algorithmName == null || algorithmName.isBlank()) {
            return defaultAlgorithm;
        }
        return algorithmsProvider.findAlgorithm(algorithmName)
                .orElseThrow(() -> AlgorithmNotFoundException.fromName(algorithmName));
    }

    private Set<Symbol> findSymbolsByNameOrDefault(Collection<String> symbolNames) {
        if (symbolNames == null || symbolNames.isEmpty()) {
            return symbolsProvider.getAllSymbols();
        }
        Set<Symbol> symbols = symbolsProvider.getAllSymbolsByNameIn(symbolNames);
        if (symbolNames.size() == symbols.size()) {
            return symbols;
        }
        List<String> notFoundNames = symbolNames.stream()
                .filter(s -> symbolsProvider.findSymbolByName(s).isEmpty())
                .toList();
        if (!notFoundNames.isEmpty()) {
            throw SymbolNotFoundException.fromNames(notFoundNames);
        }
        return symbols;
    }
}
