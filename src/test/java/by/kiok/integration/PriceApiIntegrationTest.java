package by.kiok.integration;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import by.kiok.domain.PriceSnapshot;
import by.kiok.config.TradingPairProperties;
import by.kiok.service.PriceStorageService;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

/**
 * - JPQL, native AVG and the half-open period are checked against the real database.
 * - The scheduler is off, the data is seeded by the test.
 */
class PriceApiIntegrationTest extends AbstractDataIntegrationTest {

    private static final String SEP_1 = "2026-09-01T00:00:00Z";
    private static final String SEP_3 = "2026-09-03T00:00:00Z";
    private static final String SEP_4 = "2026-09-04T00:00:00Z";
    private static final String SEP_5 = "2026-09-05T00:00:00Z";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private PriceStorageService storageService;

    @Autowired
    private TradingPairProperties tradingPair;

    @BeforeEach
    void seedPrices() {
        jdbc.update("DELETE FROM price_record");
        save("500", "2026-09-01T10:00:00Z");
        save("300", "2026-09-02T10:00:00Z");
        save("100", "2026-09-03T10:00:00Z");
        save("400", "2026-09-04T10:00:00Z");
    }

    @Nested
    class Latest {

        @Test
        void latestIsTheMostRecentlyFetchedRecord() throws Exception {
            mockMvc.perform(get("/api/v1/prices/latest"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.symbol").value(tradingPair.symbol()))
                    .andExpect(jsonPath("$.price").value("400"))
                    .andExpect(jsonPath("$.fetchedAt").value("2026-09-04T10:00:00Z"));
        }

        @Test
        void latestIs404WhenTableIsEmpty() throws Exception {
            jdbc.update("DELETE FROM price_record");

            mockMvc.perform(get("/api/v1/prices/latest"))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.status").value(404));
        }
    }

    @Nested
    class Average {

        @Test
        void averageOfAllRecords() throws Exception {
            mockMvc.perform(get("/api/v1/prices/average").param("from", SEP_1).param("to", SEP_5))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.averagePrice").value(325));
        }

        @Test
        void periodIncludesFromAndExcludesTo() throws Exception {
            mockMvc.perform(get("/api/v1/prices/average")
                            .param("from", "2026-09-01T10:00:00Z").param("to", "2026-09-02T10:00:00Z"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.averagePrice").value(500));
        }

        @Test
        void averageOfEmptyPeriodIs404() throws Exception {
            mockMvc.perform(get("/api/v1/prices/average")
                            .param("from", "2025-01-01T00:00:00Z").param("to", "2025-02-01T00:00:00Z"))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class Page {

        @Test
        void firstPageIsOrderedOldestFirst() throws Exception {
            mockMvc.perform(get("/api/v1/prices")
                            .param("from", SEP_1).param("to", SEP_5).param("page", "0").param("size", "3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(3))
                    .andExpect(jsonPath("$.items[0].price").value("500"))
                    .andExpect(jsonPath("$.items[2].price").value("100"))
                    .andExpect(jsonPath("$.page").value(0))
                    .andExpect(jsonPath("$.size").value(3))
                    .andExpect(jsonPath("$.totalElements").value(4))
                    .andExpect(jsonPath("$.hasNext").value(true));
        }

        @Test
        void lastPageHasNoNext() throws Exception {
            mockMvc.perform(get("/api/v1/prices")
                            .param("from", SEP_1).param("to", SEP_5).param("page", "1").param("size", "3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(1))
                    .andExpect(jsonPath("$.items[0].price").value("400"))
                    .andExpect(jsonPath("$.hasNext").value(false));
        }

        @Test
        void defaultSizeIsUsedWhenNotPassed() throws Exception {
            mockMvc.perform(get("/api/v1/prices").param("from", SEP_1).param("to", SEP_5))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.size").value(20))
                    .andExpect(jsonPath("$.items.length()").value(4));
        }

        @Test
        void emptyPeriodGivesEmptyPageNotAnError() throws Exception {
            mockMvc.perform(get("/api/v1/prices")
                            .param("from", "2025-01-01T00:00:00Z").param("to", "2025-02-01T00:00:00Z"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.items.length()").value(0))
                    .andExpect(jsonPath("$.totalElements").value(0))
                    .andExpect(jsonPath("$.hasNext").value(false));
        }

    }

    @Nested
    class Trend {

        @Test
        void trendIsDownwardWhenLastPriceIsLowerThanFirst() throws Exception {
            mockMvc.perform(get("/api/v1/prices/trend").param("from", SEP_1).param("to", SEP_5))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.symbol").value(tradingPair.symbol()))
                    .andExpect(jsonPath("$.start_date").value(SEP_1))
                    .andExpect(jsonPath("$.end_date").value(SEP_5))
                    .andExpect(jsonPath("$.trend").value("DOWNWARD"));
        }

        @Test
        void trendIsUpwardWhenLastPriceIsHigherThanFirst() throws Exception {
            mockMvc.perform(get("/api/v1/prices/trend").param("from", SEP_3).param("to", SEP_5))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.trend").value("UPWARD"));
        }

        @Test
        void trendOfSingleRecordIsFlat() throws Exception {
            mockMvc.perform(get("/api/v1/prices/trend").param("from", SEP_3).param("to", SEP_4))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.trend").value("FLAT"));
        }

        @Test
        void trendOfEmptyPeriodIs404() throws Exception {
            mockMvc.perform(get("/api/v1/prices/trend")
                            .param("from", "2025-01-01T00:00:00Z").param("to", "2025-02-01T00:00:00Z"))
                    .andExpect(status().isNotFound());
        }
    }


    @Nested
    class Validation {

        @Test
        void fromAfterToIs400() throws Exception {
            mockMvc.perform(get("/api/v1/prices/average").param("from", SEP_5).param("to", SEP_1))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void sizeAboveMaximumIs400() throws Exception {
            mockMvc.perform(get("/api/v1/prices").param("from", SEP_1).param("to", SEP_5).param("size", "101"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void negativePageIs400() throws Exception {
            mockMvc.perform(get("/api/v1/prices").param("from", SEP_1).param("to", SEP_5).param("page", "-1"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void missingParameterIs400() throws Exception {
            mockMvc.perform(get("/api/v1/prices/trend").param("from", SEP_1))
                    .andExpect(status().isBadRequest());
        }
    }

    private void save(String price, String fetchedAt) {
        Instant time = Instant.parse(fetchedAt);
        storageService.saveIfAbsent(new PriceSnapshot(tradingPair.symbol(), new BigDecimal(price), time), time);
    }
}
