package by.kiok.scheduler;

import by.kiok.service.PricePollingService;
import by.kiok.exception.PriceSourceException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Thin trigger for {@link PricePollingService}
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(prefix = "binance.polling", name = "enabled", havingValue = "true")
public class PriceScheduler {

    private final PricePollingService pricePollingService;

    /**
     * the next run starts one interval after the previous one finished
     */
    @Scheduled(fixedDelayString = "${binance.polling.interval}")
    public void poll() {
        try {
            pricePollingService.fetchAndStore();
        } catch (PriceSourceException e) {
            logSourceFailure(e);
        } catch (Exception e) {
            log.error("Unexpected error during price polling, will retry on the next tick", e);
        }
    }

    private void logSourceFailure(PriceSourceException e) {
        switch (e.getType()) {
            case RATE_LIMITED, SERVER_ERROR, NETWORK_ERROR ->
                    log.warn("Poll failed [{}]: {}", e.getType(), e.getMessage());
            case IP_BANNED, CLIENT_ERROR, INVALID_RESPONSE ->
                    log.error("Poll failed [{}]: {}", e.getType(), e.getMessage());
        }
    }
}
