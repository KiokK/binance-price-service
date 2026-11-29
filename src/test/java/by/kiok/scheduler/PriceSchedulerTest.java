package by.kiok.scheduler;

import by.kiok.exception.PriceSourceException;
import by.kiok.exception.PriceSourceException.Type;
import by.kiok.service.PricePollingService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PriceSchedulerTest {

    @Mock
    private PricePollingService pricePollingService;

    @InjectMocks
    private PriceScheduler scheduler;

    @Test
    void runsOnePollingCycle() {
        scheduler.poll();

        verify(pricePollingService).fetchAndStore();
    }

    @ParameterizedTest
    @EnumSource(Type.class)
    void neverPropagatesBinanceFailures(Type type) {
        when(pricePollingService.fetchAndStore()).thenThrow(new PriceSourceException(type, "boom"));

        assertThatCode(scheduler::poll).doesNotThrowAnyException();
    }

    @Test
    void neverPropagatesUnexpectedErrors() {
        when(pricePollingService.fetchAndStore()).thenThrow(new IllegalStateException("database is down"));

        assertThatCode(scheduler::poll).doesNotThrowAnyException();
    }
}
