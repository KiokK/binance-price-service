package by.kiok.service;

import by.kiok.config.ApiProperties;
import by.kiok.config.TradingPairProperties;
import by.kiok.domain.PriceEntity;
import by.kiok.domain.Trend;
import by.kiok.dto.PricePageResponse;
import by.kiok.dto.TrendResponse;
import by.kiok.exception.InvalidPagingException;
import by.kiok.exception.InvalidRequestedPeriodException;
import by.kiok.exception.PriceNotFoundException;
import by.kiok.mapper.PriceMapper;
import by.kiok.repository.PriceRepository;
import by.kiok.service.impl.PriceQueryServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mapstruct.factory.Mappers;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PriceQueryServiceImplTest {

    private static final String SYMBOL = "BNBUSDT";
    private static final Instant FROM = Instant.parse("2026-09-01T00:00:00Z");
    private static final Instant TO = Instant.parse("2026-10-01T00:00:00Z");
    private static final int MAX_PAGE_SIZE = 100;

    @Mock
    private PriceRepository repository;

    private PriceQueryServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new PriceQueryServiceImpl(repository, Mappers.getMapper(PriceMapper.class),
                new TradingPairProperties(SYMBOL), new ApiProperties(20, MAX_PAGE_SIZE));
    }


    @Nested
    class Latest {

        @Test
        void latestReturnsNewestStoredRecordAsDto() {
            when(repository.findFirstBySymbolOrderByFetchedAtDescIdDesc(SYMBOL))
                    .thenReturn(Optional.of(record("612.340000000000000000")));

            var response = service.getLatest();

            assertThat(response.symbol()).isEqualTo(SYMBOL);
            assertThat(response.price()).isEqualTo("612.34");
            assertThat(response.fetchedAt()).isEqualTo(Instant.parse("2026-09-10T10:00:05Z"));
        }

        @Test
        void latestFailsWhenNothingIsStored() {
            when(repository.findFirstBySymbolOrderByFetchedAtDescIdDesc(SYMBOL)).thenReturn(Optional.empty());

            assertThatThrownBy(service::getLatest).isInstanceOf(PriceNotFoundException.class);
        }

    }

    @Nested
    class Average {

        @Test
        void averageReturnsValueCalculatedByDatabase() {
            when(repository.findAveragePrice(SYMBOL, FROM, TO)).thenReturn(Optional.of(new BigDecimal("10.2000")));

            assertThat(service.getAveragePrice(FROM, TO).averagePrice()).isEqualByComparingTo("10.2");
        }

        @Test
        void averageFailsOnEmptyPeriod() {
            when(repository.findAveragePrice(SYMBOL, FROM, TO)).thenReturn(Optional.empty());

            assertThatThrownBy(() -> service.getAveragePrice(FROM, TO)).isInstanceOf(PriceNotFoundException.class);
        }

        @Test
        void averageRejectsFromAfterTo() {
            assertThatThrownBy(() -> service.getAveragePrice(TO, FROM)).isInstanceOf(InvalidRequestedPeriodException.class);
            verifyNoInteractions(repository);
        }

    }

    @Nested
    class Page {

        @Test
        void pageUsesRequestedPositionAndFixedSortOldestFirst() {
            when(repository.findPageInPeriod(eq(SYMBOL), eq(FROM), eq(TO), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of(record("1")), PageRequest.of(2, 50), 101));

            PricePageResponse response = service.getPrices(FROM, TO, 2, 50);

            assertThat(response.items()).hasSize(1);
            assertThat(response.page()).isEqualTo(2);
            assertThat(response.size()).isEqualTo(50);
            assertThat(response.totalElements()).isEqualTo(101);
            assertThat(response.hasNext()).isFalse();

            ArgumentCaptor<Pageable> captor = ArgumentCaptor.forClass(Pageable.class);
            verify(repository).findPageInPeriod(eq(SYMBOL), eq(FROM), eq(TO), captor.capture());
            assertThat(captor.getValue().getPageNumber()).isEqualTo(2);
            assertThat(captor.getValue().getPageSize()).isEqualTo(50);
            assertThat(captor.getValue().getSort())
                    .isEqualTo(Sort.by(Sort.Order.asc("fetchedAt"), Sort.Order.asc("id")));
        }

        @ParameterizedTest
        @CsvSource({"-1, 20", "0, 0", "0, -5", "0, 101"})
        void pageRejectsInvalidPaging(int page, int size) {
            assertThatThrownBy(() -> service.getPrices(FROM, TO, page, size))
                    .isInstanceOf(InvalidPagingException.class);
            verifyNoInteractions(repository);
        }

        @Test
        void pageAcceptsMaxSize() {
            when(repository.findPageInPeriod(eq(SYMBOL), eq(FROM), eq(TO), any(Pageable.class)))
                    .thenReturn(new PageImpl<>(List.of()));

            assertThat(service.getPrices(FROM, TO, 0, MAX_PAGE_SIZE).items()).isEmpty();
        }

        @Test
        void pageRejectsFromAfterTo() {
            assertThatThrownBy(() -> service.getPrices(TO, FROM, 0, 20)).isInstanceOf(InvalidRequestedPeriodException.class);
        }

    }

    @Nested
    class Trending {

        @Test
        void trendIsUpwardWhenLastPriceIsHigherThanFirst() {
            stubFirstAndLast("600", "650");

            TrendResponse response = service.getTrend(FROM, TO);

            assertThat(response.symbol()).isEqualTo(SYMBOL);
            assertThat(response.startDate()).isEqualTo(FROM);
            assertThat(response.endDate()).isEqualTo(TO);
            assertThat(response.trend()).isEqualTo(Trend.UPWARD);
        }

        @Test
        void trendIsDownwardWhenLastPriceIsLowerThanFirst() {
            stubFirstAndLast("650", "600");

            assertThat(service.getTrend(FROM, TO).trend()).isEqualTo(Trend.DOWNWARD);
        }

        @Test
        void trendIsFlatWhenPricesAreEqualIgnoringScale() {
            stubFirstAndLast("600.0", "600.00");

            assertThat(service.getTrend(FROM, TO).trend()).isEqualTo(Trend.FLAT);
        }

        @Test
        void trendOfSingleRecordIsFlat() {
            PriceEntity only = record("600");
            when(repository.findEarliestInPeriod(eq(SYMBOL), eq(FROM), eq(TO), any(Pageable.class)))
                    .thenReturn(List.of(only));
            when(repository.findLatestInPeriod(eq(SYMBOL), eq(FROM), eq(TO), any(Pageable.class)))
                    .thenReturn(List.of(only));

            assertThat(service.getTrend(FROM, TO).trend()).isEqualTo(Trend.FLAT);
        }

        @Test
        void trendFailsOnEmptyPeriod() {
            when(repository.findEarliestInPeriod(eq(SYMBOL), eq(FROM), eq(TO), any(Pageable.class)))
                    .thenReturn(List.of());

            assertThatThrownBy(() -> service.getTrend(FROM, TO)).isInstanceOf(PriceNotFoundException.class);
        }

        @Test
        void trendRejectsFromAfterTo() {
            assertThatThrownBy(() -> service.getTrend(TO, FROM)).isInstanceOf(InvalidRequestedPeriodException.class);
        }
    }

    private void stubFirstAndLast(String firstPrice, String lastPrice) {
        when(repository.findEarliestInPeriod(eq(SYMBOL), eq(FROM), eq(TO), any(Pageable.class)))
                .thenReturn(List.of(record(firstPrice)));
        when(repository.findLatestInPeriod(eq(SYMBOL), eq(FROM), eq(TO), any(Pageable.class)))
                .thenReturn(List.of(record(lastPrice)));
    }

    private static PriceEntity record(String price) {
        return new PriceEntity(SYMBOL, new BigDecimal(price),
                Instant.parse("2026-09-10T10:00:00Z"), Instant.parse("2026-09-10T10:00:05Z"));
    }

}
