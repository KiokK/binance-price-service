package by.kiok.config;

import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Price polling settings. Both values are consumed by annotations on
 * {@link by.kiok.scheduler.PriceScheduler} (they only accept strings), this class is the typed,
 * validated declaration of them: a wrong value fails the startup, not the first poll.
 *
 * @param enabled  switch for the scheduler; tests that must not call Binance set it to false
 * @param interval pause between the end of one poll and the start of the next (ISO-8601, e.g. PT30S)
 */
@Validated
@ConfigurationProperties(prefix = "binance.polling")
public record PollingProperties(
        boolean enabled,
        @NotNull Duration interval) {
}
