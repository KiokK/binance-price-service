package by.kiok.client;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Remembers until when Binance must not be called after a 429 / 418 response.
 * The longest requested pause always wins.
 * The pause set in one scheduler tick is also visible in next ticks.
 */
@Component
@RequiredArgsConstructor
public class BinanceRateLimitGuard {

    private final Clock clock;
    private final AtomicReference<Instant> pausedUntil = new AtomicReference<>(Instant.EPOCH);

    public void extendPauseFor(Duration duration) {
        Instant candidateOnNewStartTime = clock.instant().plus(duration);
        pausedUntil.accumulateAndGet(candidateOnNewStartTime,
                (current, next) -> next.isAfter(current) ? next : current);
    }

    /**
     * @return true if the current moment is strictly earlier than {@link #pausedUntil}
     */
    public boolean isPaused() {
        return clock.instant().isBefore(pausedUntil.get());
    }

    /**
     * @return How much longer do we have to wait or ZERO
     */
    public Duration remainingPause() {
        Duration remaining = Duration.between(clock.instant(), pausedUntil.get());
        return remaining.isNegative() ? Duration.ZERO : remaining;
    }
}
