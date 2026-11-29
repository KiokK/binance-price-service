package by.kiok.service.impl;

import by.kiok.client.BinanceRateLimitGuard;
import by.kiok.domain.PriceSnapshot;
import by.kiok.service.PollResult;
import by.kiok.service.PricePollingService;
import by.kiok.client.PriceSource;
import by.kiok.service.PriceStorageService;
import by.kiok.exception.PriceSourceException;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/** Not transactional: the slow call to the source must not hold a database connection. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PricePollingServiceImpl implements PricePollingService {

    private final PriceSource priceSource;
    private final PriceStorageService priceStorageService;
    private final BinanceRateLimitGuard rateLimitGuard;
    private final Clock clock;

    @Override
    public PollResult fetchAndStore() {
        if (rateLimitGuard.isPaused()) {
            log.debug("Polling skipped, the source asked for a pause, {} left", rateLimitGuard.remainingPause());
            return PollResult.PAUSED;
        }

        PriceSnapshot snapshot = fetch();
        Instant fetchedAt = Instant.now(clock).truncatedTo(ChronoUnit.MILLIS);

        if (!priceStorageService.saveIfAbsent(snapshot, fetchedAt)) {
            log.debug("{} snapshot with closeTime {} is already stored, skipping",
                    snapshot.symbol(), snapshot.closeTime());
            return PollResult.ALREADY_STORED;
        }
        log.info("Stored {} average price {} (closeTime {})",
                snapshot.symbol(), snapshot.price(), snapshot.closeTime());
        return PollResult.STORED;
    }

    private PriceSnapshot fetch() {
        try {
            return priceSource.fetchCurrentPrice();
        } catch (PriceSourceException e) {
            if (e.getRetryAfter() != null) {
                rateLimitGuard.extendPauseFor(e.getRetryAfter());
            }
            throw e;
        }
    }
}
