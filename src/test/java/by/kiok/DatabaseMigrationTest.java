package by.kiok;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import by.kiok.domain.PriceRecord;
import by.kiok.repository.PriceRecordRepository;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Disabled("Run for check price_record creation by testcontainers. Requires a running Docker.")
@SpringBootTest
@Testcontainers
class DatabaseMigrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine");

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    PriceRecordRepository repository;

    @Test
    void liquibaseCreatesPriceRecordTable() {
        List<String> columns = jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'price_record'",
                String.class);

        assertThat(columns)
                .containsExactlyInAnyOrder("id", "symbol", "price", "source_close_time", "fetched_at");
    }

    @Test
    void sameSymbolAndSourceCloseTimeIsRejected() {
        Timestamp closeTime = Timestamp.from(Instant.parse("2026-11-24T10:00:00Z"));
        String sql = "INSERT INTO price_record (symbol, price, source_close_time, fetched_at) VALUES (?, ?, ?, ?)";

        jdbc.update(sql, "TESTUSDT", new BigDecimal("1.23"), closeTime, Timestamp.from(Instant.now()));

        assertThatThrownBy(() ->
                jdbc.update(sql, "TESTUSDT", new BigDecimal("1.23"), closeTime, Timestamp.from(Instant.now())))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void entitySavedAndReadBack() {
        Instant closeTime = Instant.parse("2026-11-24T11:00:00Z");
        Instant fetchedAt = Instant.parse("2026-11-24T11:00:05Z");
        BigDecimal price = new BigDecimal("612.345678901234567890");

        PriceRecord saved = repository.saveAndFlush(new PriceRecord("MAPUSDT", price, closeTime, fetchedAt));
        PriceRecord loaded = repository.findById(saved.getId()).orElseThrow();

        assertThat(loaded.getPrice()).isEqualByComparingTo(price);
        assertThat(loaded.getSourceCloseTime()).isEqualTo(closeTime);
        assertThat(loaded.getFetchedAt()).isEqualTo(fetchedAt);
    }
}
