package by.kiok.web;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import by.kiok.domain.Trend;
import by.kiok.service.PriceQueryService;
import by.kiok.exception.InvalidRequestedPeriodException;
import by.kiok.exception.PriceNotFoundException;
import by.kiok.dto.AveragePriceResponse;
import by.kiok.dto.PricePageResponse;
import by.kiok.dto.PriceResponse;
import by.kiok.dto.TrendResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@ActiveProfiles("test")
@WebMvcTest(PriceController.class)
class PriceControllerTest {

    private static final String FROM = "2026-09-01T00:00:00Z";
    private static final String TO = "2026-10-01T00:00:00Z";

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private PriceQueryService priceService;

    @Test
    void latestReturnsSymbolPriceAndFetchedAtInIsoUtc() throws Exception {
        when(priceService.getLatest()).thenReturn(
                new PriceResponse("BNBUSDT", "612.34", Instant.parse("2026-11-24T10:00:00Z")));

        mockMvc.perform(get("/api/v1/prices/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("BNBUSDT"))
                .andExpect(jsonPath("$.price").value("612.34"))
                .andExpect(jsonPath("$.fetchedAt").value("2026-11-24T10:00:00Z"));
    }

    @Test
    void latestIs404WhenNothingStored() throws Exception {
        when(priceService.getLatest()).thenThrow(new PriceNotFoundException("No prices stored yet"));

        mockMvc.perform(get("/api/v1/prices/latest"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("No prices stored yet"));
    }

    @Test
    void averageReturnsNumber() throws Exception {
        when(priceService.getAveragePrice(Instant.parse(FROM), Instant.parse(TO)))
                .thenReturn(new AveragePriceResponse(new BigDecimal("10.2")));

        mockMvc.perform(get("/api/v1/prices/average").param("from", FROM).param("to", TO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averagePrice").value(10.2));
    }

    @Test
    void missingParameterIs400() throws Exception {
        mockMvc.perform(get("/api/v1/prices/average").param("from", FROM))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Missing required parameter 'to'"));
    }

    @Test
    void notIsoDateIs400() throws Exception {
        mockMvc.perform(get("/api/v1/prices/average").param("from", "yesterday").param("to", TO))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.message").value("Parameter 'from' has an invalid value 'yesterday'"));
    }

    @Test
    void invalidRequestFromServiceIs400() throws Exception {
        when(priceService.getAveragePrice(Instant.parse(TO), Instant.parse(FROM)))
                .thenThrow(new InvalidRequestedPeriodException("Parameter 'from' must not be after 'to'"));

        mockMvc.perform(get("/api/v1/prices/average").param("from", TO).param("to", FROM))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Parameter 'from' must not be after 'to'"));
    }

    @Test
    void pricesUseDefaultSizeAndReturnPagingFields() throws Exception {
        when(priceService.getPrices(Instant.parse(FROM), Instant.parse(TO), 0, 20)).thenReturn(
                new PricePageResponse(
                        List.of(new PriceResponse("BNBUSDT", "612.34", Instant.parse("2026-11-24T10:00:00Z"))),
                        0, 20, 135, true));

        mockMvc.perform(get("/api/v1/prices").param("from", FROM).param("to", TO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items[0].symbol").value("BNBUSDT"))
                .andExpect(jsonPath("$.items[0].price").value("612.34"))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.totalElements").value(135))
                .andExpect(jsonPath("$.hasNext").value(true));
    }

    @Test
    void pricesPassRequestedPageAndSizeToService() throws Exception {
        when(priceService.getPrices(Instant.parse(FROM), Instant.parse(TO), 3, 5))
                .thenReturn(new PricePageResponse(List.of(), 3, 5, 0, false));

        mockMvc.perform(get("/api/v1/prices")
                        .param("from", FROM).param("to", TO).param("page", "3").param("size", "5"))
                .andExpect(status().isOk());

        verify(priceService).getPrices(Instant.parse(FROM), Instant.parse(TO), 3, 5);
    }

    @Test
    void trendUsesSnakeCaseFields() throws Exception {
        when(priceService.getTrend(Instant.parse(FROM), Instant.parse(TO))).thenReturn(
                new TrendResponse("BNBUSDT", Instant.parse(FROM), Instant.parse(TO), Trend.UPWARD));

        mockMvc.perform(get("/api/v1/prices/trend").param("from", FROM).param("to", TO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("BNBUSDT"))
                .andExpect(jsonPath("$.start_date").value("2026-09-01T00:00:00Z"))
                .andExpect(jsonPath("$.end_date").value("2026-10-01T00:00:00Z"))
                .andExpect(jsonPath("$.trend").value("UPWARD"));
    }

    @Test
    void wrongHttpMethodUsesApiErrorFormat() throws Exception {
        mockMvc.perform(post("/api/v1/prices/latest"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("Method Not Allowed"));
    }

    @Test
    void unknownUrlUsesApiErrorFormat() throws Exception {
        mockMvc.perform(get("/api/v1/unknown"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.error").value("Not Found"));
    }

    @Test
    void unexpectedFailureIs500WithoutLeakingDetails() throws Exception {
        when(priceService.getLatest()).thenThrow(new IllegalStateException("password=secret"));

        mockMvc.perform(get("/api/v1/prices/latest"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.message").value("Internal server error"));
    }
}
