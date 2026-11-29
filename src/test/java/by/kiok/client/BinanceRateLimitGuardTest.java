package by.kiok.client;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;

class BinanceRateLimitGuardTest {

    private final MutableClock clock = new MutableClock(Instant.parse("2026-11-24T10:00:00Z"));
    private final BinanceRateLimitGuard guard = new BinanceRateLimitGuard(clock);

    @Test
    void isNotPausedInitially() {
        assertThat(guard.isPaused()).isFalse();
        assertThat(guard.remainingPause()).isEqualTo(Duration.ZERO);
    }

    @Test
    void isPausedUntilRequestedTimeThenResumes() {
        guard.extendPauseFor(Duration.ofSeconds(10));

        assertThat(guard.isPaused()).isTrue();
        assertThat(guard.remainingPause()).isEqualTo(Duration.ofSeconds(10));

        clock.advance(Duration.ofSeconds(9));
        assertThat(guard.isPaused()).isTrue();

        clock.advance(Duration.ofSeconds(1));
        assertThat(guard.isPaused()).isFalse();
    }

    @Test
    void longestPauseWins() {
        guard.extendPauseFor(Duration.ofSeconds(60));
        guard.extendPauseFor(Duration.ofSeconds(5));

        assertThat(guard.remainingPause()).isEqualTo(Duration.ofSeconds(60));
    }

    private static final class MutableClock extends Clock {
        private Instant now;

        MutableClock(Instant start) {
            this.now = start;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
