package by.kiok.mapper;

import by.kiok.domain.PriceEntity;
import by.kiok.domain.Trend;
import by.kiok.dto.PricePageResponse;
import by.kiok.dto.PriceResponse;
import by.kiok.dto.TrendResponse;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PriceMapperTest {

    private static final Instant FETCHED_AT = Instant.parse("2026-11-24T10:00:00Z");

    private final PriceMapper mapper = Mappers.getMapper(PriceMapper.class);

    @Test
    void priceIsShownWithoutTrailingZerosAndExponent() {
        assertThat(mapper.toResponse(record("612.340000000000000000")).price()).isEqualTo("612.34");
        assertThat(mapper.toResponse(record("100.000")).price()).isEqualTo("100");
    }

    @Test
    void responseKeepsSymbolAndFetchedAt() {
        PriceResponse response = mapper.toResponse(record("1"));

        assertThat(response.symbol()).isEqualTo("BNBUSDT");
        assertThat(response.fetchedAt()).isEqualTo(FETCHED_AT);
    }

    @Test
    void averageIsStrippedOfTrailingZeros() {
        assertThat(mapper.toAverageResponse(new BigDecimal("10.2000000000")).averagePrice())
                .isEqualTo(new BigDecimal("10.2"));
    }

    @Test
    void pageResponseCarriesPagingInformation() {
        PageImpl<PriceEntity> page = new PageImpl<>(List.of(record("1"), record("2")), PageRequest.of(0, 2), 135);

        PricePageResponse response = mapper.toPageResponse(page);

        assertThat(response.items()).hasSize(2);
        assertThat(response.page()).isZero();
        assertThat(response.size()).isEqualTo(2);
        assertThat(response.totalElements()).isEqualTo(135);
        assertThat(response.hasNext()).isTrue();
    }

    @Test
    void emptyPageGivesEmptyItemsNotNull() {
        PageImpl<PriceEntity> page = new PageImpl<>(List.of());

        PricePageResponse response = mapper.toPageResponse(page);

        assertThat(response.items()).isNotNull().isEmpty();
        assertThat(response.totalElements()).isZero();
        assertThat(response.hasNext()).isFalse();
    }

    @Test
    void lastPageHasNoNext() {
        PageImpl<PriceEntity> page = new PageImpl<>(List.of(record("1")), PageRequest.of(6, 20), 121);

        assertThat(mapper.toPageResponse(page).hasNext()).isFalse();
    }

    @Test
    void trendResponseCarriesRequestedBounds() {
        Instant from = Instant.parse("2026-09-01T00:00:00Z");
        Instant to = Instant.parse("2026-09-30T23:59:59Z");

        TrendResponse response = mapper.toTrendResponse("BNBUSDT", from, to, Trend.UPWARD);

        assertThat(response.symbol()).isEqualTo("BNBUSDT");
        assertThat(response.startDate()).isEqualTo(from);
        assertThat(response.endDate()).isEqualTo(to);
        assertThat(response.trend()).isEqualTo(Trend.UPWARD);
    }

    private static PriceEntity record(String price) {
        return new PriceEntity("BNBUSDT", new BigDecimal(price), Instant.parse("2026-11-24T09:59:59Z"), FETCHED_AT);
    }
}
