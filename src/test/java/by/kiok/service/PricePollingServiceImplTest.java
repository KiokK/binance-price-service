package by.kiok.service;

import by.kiok.client.BinanceRateLimitGuard;
import by.kiok.client.PriceSource;
import by.kiok.domain.PriceSnapshot;
import by.kiok.exception.PriceSourceException;
import by.kiok.exception.PriceSourceException.Type;
import by.kiok.service.impl.PricePollingServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PricePollingServiceImplTest {

    private static final Instant NOW = Instant.parse("2026-11-24T10:00:00.123456Z");
    private static final Instant FETCHED_AT = Instant.parse("2026-11-24T10:00:00.123Z");
    private static final PriceSnapshot SNAPSHOT = new PriceSnapshot(
            "BNBUSDT", new BigDecimal("612.34"), Instant.parse("2026-11-24T09:59:59Z"));

    @Mock
    private PriceSource priceSource;

    @Mock
    private PriceStorageService priceStorageService;

    @Mock
    private BinanceRateLimitGuard rateLimitGuard;

    private PricePollingServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PricePollingServiceImpl(
                priceSource, priceStorageService, rateLimitGuard, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void storesSnapshotWithFetchedAtTruncatedToMillis() {
        when(priceSource.fetchCurrentPrice()).thenReturn(SNAPSHOT);
        when(priceStorageService.saveIfAbsent(SNAPSHOT, FETCHED_AT)).thenReturn(true);

        assertThat(service.fetchAndStore()).isEqualTo(PollResult.STORED);

        verify(priceStorageService).saveIfAbsent(SNAPSHOT, FETCHED_AT);
    }

    @Test
    void reportsAlreadyStoredSnapshot() {
        when(priceSource.fetchCurrentPrice()).thenReturn(SNAPSHOT);
        when(priceStorageService.saveIfAbsent(SNAPSHOT, FETCHED_AT)).thenReturn(false);

        assertThat(service.fetchAndStore()).isEqualTo(PollResult.ALREADY_STORED);
    }

    @Test
    void doesNotCallTheSourceWhileThePauseIsActive() {
        when(rateLimitGuard.isPaused()).thenReturn(true);
        when(rateLimitGuard.remainingPause()).thenReturn(Duration.ofSeconds(5));

        assertThat(service.fetchAndStore()).isEqualTo(PollResult.PAUSED);

        verifyNoInteractions(priceSource, priceStorageService);
    }

    @Test
    void remembersThePauseTheSourceAsksForAndRethrows() {
        PriceSourceException failure =
                new PriceSourceException(Type.RATE_LIMITED, "slow down", Duration.ofSeconds(10));
        when(priceSource.fetchCurrentPrice()).thenThrow(failure);

        assertThatThrownBy(service::fetchAndStore).isSameAs(failure);

        verify(rateLimitGuard).extendPauseFor(Duration.ofSeconds(10));
        verifyNoInteractions(priceStorageService);
    }

    @Test
    void doesNotPauseOnFailureWithoutRequestedPause() {
        when(priceSource.fetchCurrentPrice()).thenThrow(new PriceSourceException(Type.SERVER_ERROR, "boom"));

        assertThatThrownBy(service::fetchAndStore).isInstanceOf(PriceSourceException.class);

        verify(rateLimitGuard, never()).extendPauseFor(any(Duration.class));
        verifyNoInteractions(priceStorageService);
    }
}
