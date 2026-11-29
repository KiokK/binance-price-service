package by.kiok.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import by.kiok.domain.PriceSnapshot;
import by.kiok.repository.PriceRepository;
import java.math.BigDecimal;
import java.time.Instant;

import by.kiok.service.impl.PriceStorageServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class PriceStorageServiceImplTest {

    private static final PriceSnapshot SNAPSHOT = new PriceSnapshot(
            "BNBUSDT", new BigDecimal("612.34"), Instant.parse("2026-11-24T09:59:59Z"));

    private static final Instant FETCHED_AT = Instant.parse("2026-11-24T10:00:00.123Z");

    @Mock
    private PriceRepository repository;

    @InjectMocks
    private PriceStorageServiceImpl service;

    @Test
    void returnsTrueWhenRowWasInserted() {
        when(repository.insertIfAbsent("BNBUSDT", SNAPSHOT.price(), SNAPSHOT.closeTime(), FETCHED_AT))
                .thenReturn(1);

        assertThat(service.saveIfAbsent(SNAPSHOT, FETCHED_AT)).isTrue();
    }

    @Test
    void returnsFalseWhenSnapshotAlreadyExisted() {
        when(repository.insertIfAbsent("BNBUSDT", SNAPSHOT.price(), SNAPSHOT.closeTime(), FETCHED_AT))
                .thenReturn(0);

        assertThat(service.saveIfAbsent(SNAPSHOT, FETCHED_AT)).isFalse();
        verify(repository).insertIfAbsent("BNBUSDT", SNAPSHOT.price(), SNAPSHOT.closeTime(), FETCHED_AT);
    }
}
