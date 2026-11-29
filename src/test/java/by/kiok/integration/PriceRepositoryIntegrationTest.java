package by.kiok.integration;

import by.kiok.domain.PriceEntity;
import by.kiok.domain.PriceSnapshot;
import by.kiok.repository.PriceRepository;
import by.kiok.service.PriceStorageService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PriceRepositoryIntegrationTest extends AbstractDataIntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PriceRepository repository;

    @Autowired
    private PriceStorageService storageService;

    @BeforeEach
    void cleanTable() {
        jdbc.update("DELETE FROM price_record");
    }

    @Test
    void liquibaseCreatesPriceRecordTable() {
        List<String> columns = jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'price_record'",
                String.class);

        assertThat(columns)
                .containsExactlyInAnyOrder("id", "symbol", "price", "source_close_time", "fetched_at");
    }

    @Test
    void databaseRejectsSameSymbolAndSourceCloseTime() {
        Timestamp closeTime = Timestamp.from(Instant.parse("2026-11-24T10:00:00Z"));
        String sql = "INSERT INTO price_record (symbol, price, source_close_time, fetched_at) VALUES (?, ?, ?, ?)";

        jdbc.update(sql, "TESTUSDT", new BigDecimal("1.23"), closeTime, Timestamp.from(Instant.now()));

        assertThatThrownBy(() ->
                jdbc.update(sql, "TESTUSDT", new BigDecimal("1.23"), closeTime, Timestamp.from(Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void entityIsSavedAndReadBackWithoutLosingPrecision() {
        Instant closeTime = Instant.parse("2026-11-24T11:00:00Z");
        Instant fetchedAt = Instant.parse("2026-11-24T11:00:05Z");
        BigDecimal price = new BigDecimal("612.345678901234567890");

        PriceEntity saved = repository.saveAndFlush(new PriceEntity("MAPUSDT", price, closeTime, fetchedAt));
        PriceEntity loaded = repository.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getPrice()).isEqualByComparingTo(price);
        assertThat(loaded.getSourceCloseTime()).isEqualTo(closeTime);
        assertThat(loaded.getFetchedAt()).isEqualTo(fetchedAt);
    }

    @Test
    void saveIfAbsentIgnoresDuplicateSnapshot() {
        Instant closeTime = Instant.parse("2026-11-24T12:00:00Z");
        PriceSnapshot snapshot = new PriceSnapshot("DUPUSDT", new BigDecimal("10.5"), closeTime);

        boolean first = storageService.saveIfAbsent(snapshot, Instant.parse("2026-11-24T12:00:05.123Z"));
        boolean second = storageService.saveIfAbsent(snapshot, Instant.parse("2026-11-24T12:00:35.456Z"));

        assertThat(first).isTrue();
        assertThat(second).isFalse();
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void periodQueriesUseHalfOpenIntervalAndFixedOrder() {
        Instant t0 = Instant.parse("2026-11-24T10:00:00Z");
        Instant t1 = Instant.parse("2026-11-24T10:01:00Z");
        Instant t2 = Instant.parse("2026-11-24T10:02:00Z");
        save("PERUSDT", "10", t0);
        save("PERUSDT", "20", t1);
        save("PERUSDT", "40", t2);

        assertThat(repository.findAveragePrice("PERUSDT", t0, t2).orElseThrow()).isEqualByComparingTo("15");
        assertThat(repository.findAveragePrice("PERUSDT", t2.plusSeconds(1), t2.plusSeconds(60))).isEmpty();

        Page<PriceEntity> page = repository.findPageInPeriod("PERUSDT", t0, t2,
                PageRequest.of(0, 1, Sort.by(Sort.Order.asc("fetchedAt"), Sort.Order.asc("id"))));
        assertThat(page.getTotalElements()).isEqualTo(2);
        assertThat(page.hasNext()).isTrue();
        assertThat(page.getContent().get(0).getFetchedAt()).isEqualTo(t0);

        PageRequest one = PageRequest.of(0, 1);
        assertThat(repository.findEarliestInPeriod("PERUSDT", t0, t2, one).get(0).getPrice())
                .isEqualByComparingTo("10");
        assertThat(repository.findLatestInPeriod("PERUSDT", t0, t2, one).get(0).getPrice())
                .isEqualByComparingTo("20");
        assertThat(repository.findFirstBySymbolOrderByFetchedAtDescIdDesc("PERUSDT").orElseThrow().getPrice())
                .isEqualByComparingTo("40");
    }

    @Test
    void queriesDoNotMixSymbols() {
        Instant time = Instant.parse("2026-11-24T10:00:00Z");
        save("AAAUSDT", "10", time);
        save("BBBUSDT", "99", time);

        assertThat(repository.findAveragePrice("AAAUSDT", time, time.plusSeconds(1)).orElseThrow())
                .isEqualByComparingTo("10");
    }

    private void save(String symbol, String price, Instant time) {
        storageService.saveIfAbsent(new PriceSnapshot(symbol, new BigDecimal(price), time), time);
    }
}
