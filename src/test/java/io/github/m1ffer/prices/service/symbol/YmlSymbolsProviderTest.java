package io.github.m1ffer.prices.service.symbol;

import io.github.m1ffer.prices.model.Symbol;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class YmlSymbolsProviderTest {
    @Test
    void shouldNormalizeConfigAndReturnImmutableSymbols() {
        YmlSymbolsProvider provider = new YmlSymbolsProvider(List.of("  btcusdt ", "EthUsdt"));

        Set<Symbol> all = provider.getAllSymbols();
        assertEquals(Set.of(new Symbol("BTCUSDT"), new Symbol("ETHUSDT")), all);
        assertThrows(UnsupportedOperationException.class, () -> all.add(new Symbol("SOLUSDT")));
    }

    @Test
    void shouldFindSymbolCaseInsensitivelyAndTrimWhitespace() {
        YmlSymbolsProvider provider = new YmlSymbolsProvider(List.of("BTCUSDT"));

        assertEquals(Optional.of(new Symbol("BTCUSDT")), provider.findSymbolByName("  btcusdt "));
        assertTrue(provider.findSymbolByName("ETHUSDT").isEmpty());
        assertTrue(provider.findSymbolByName(null).isEmpty());
    }

    @Test
    void shouldReturnOnlyKnownSymbolsForCollectionLookup() {
        YmlSymbolsProvider provider = new YmlSymbolsProvider(List.of("BTCUSDT", "ETHUSDT"));

        Set<Symbol> found = provider.getAllSymbolsByNameIn(List.of("btcusdt", "  ETHUSDT ", "DOGEUSDT"));

        assertEquals(Set.of(new Symbol("BTCUSDT"), new Symbol("ETHUSDT")), found);
    }

    @Test
    void shouldThrowOnDuplicateNormalizedSymbolsInConfig() {
        assertThrows(IllegalStateException.class,
                () -> new YmlSymbolsProvider(List.of("btcusdt", " BTCUSDT ")));
    }
}
