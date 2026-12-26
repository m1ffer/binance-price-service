package io.github.m1ffer.prices.scheduler;

import io.github.m1ffer.prices.client.BinancePriceClient;
import io.github.m1ffer.prices.client.dto.response.FetchedPriceResponse;
import io.github.m1ffer.prices.client.exception.ApiException;
import io.github.m1ffer.prices.client.exception.RateLimitException;
import io.github.m1ffer.prices.client.exception.TransientException;
import io.github.m1ffer.prices.model.Symbol;
import io.github.m1ffer.prices.service.PriceService;
import io.github.m1ffer.prices.service.symbol.SymbolsProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
public class PricePollingScheduler {
    private final BinancePriceClient client;
    private final PriceService priceService;
    private final Duration defaultRateLimitPause;
    private final Clock clock;
    private final SymbolsProvider symbolsProvider;

    private Instant pauseUntil = Instant.MIN;

    public PricePollingScheduler(
            BinancePriceClient client,
            PriceService priceService,
            @Value("${scheduler.default-rate-limit-pause}") Duration defaultRateLimitPause,
            SymbolsProvider symbolsProvider,
            Clock clock
    ) {
        this.client = client;
        this.priceService = priceService;
        this.defaultRateLimitPause = defaultRateLimitPause;
        this.symbolsProvider = symbolsProvider;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${scheduler.poll-interval}")
    public void pollAndSavePrice() {
        Instant now = Instant.now(clock);
        if (now.isBefore(pauseUntil)) {
            log.warn("Price fetching paused until {}. Skipping tick.", pauseUntil);
            return;
        }
        //TODO переделать
        for (Symbol symbol : symbolsProvider.getAllSymbols()) {
            try {
                FetchedPriceResponse response = client.fetchAveragePrice(symbol);
                priceService.savePrice(symbol, response.price(), response.fetchedAt());
                log.info(
                    "Successfully fetched and saved price for {}: {} at {}",
                    symbol.getName(),
                    response.price(),
                    response.fetchedAt()
                );
            } catch (RateLimitException e) {
                pauseUntil = Instant.now(clock).plus(e.getRetryAfter().orElse(defaultRateLimitPause));
                log.warn(
                    "Rate limit hit from Binance while fetching {}. Scheduler paused until {}",
                    symbol.getName(),
                    pauseUntil
                );
                break;
            } catch (TransientException e) {
                log.warn("Transient error while fetching {}: {}", symbol.getName(), e.getMessage());
                log.debug("Transient error details for {}", symbol.getName(), e);
            } catch (ApiException e) {
                log.error("API error while fetching {}: {}", symbol.getName(), e.getMessage());
                log.debug("API error details for {}", symbol.getName(), e);
            } catch (Exception e) {
                log.error("Unexpected error during price fetch for {}", symbol.getName(), e);
            }
        }
    }
}
