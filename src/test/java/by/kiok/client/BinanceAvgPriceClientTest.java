package by.kiok.client;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.equalTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.stubFor;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.verify;
import static org.assertj.core.api.Assertions.assertThat;

import by.kiok.config.BinanceClientConfig;
import by.kiok.config.BinanceClientProperties;
import by.kiok.config.TradingPairProperties;
import by.kiok.domain.PriceSnapshot;
import by.kiok.exception.PriceSourceException;
import by.kiok.exception.PriceSourceException.Type;
import com.github.tomakehurst.wiremock.junit5.WireMockRuntimeInfo;
import com.github.tomakehurst.wiremock.junit5.WireMockTest;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

@WireMockTest
class BinanceAvgPriceClientTest {

    private static final String AVG_PRICE_URI = "/api/v3/avgPrice";
    private static final String SYMBOL_PARAM = "symbol";
    private static final String RETRY_AFTER_HEADER = "Retry-After";
    private static final String SYMBOL = "BNBUSDT";
    private static final Duration DEFAULT_RETRY_AFTER = Duration.ofSeconds(60);

    private String baseUrl;
    private BinanceAvgPriceClient client;

    @BeforeEach
    void setUp(WireMockRuntimeInfo wireMock) {
        baseUrl = wireMock.getHttpBaseUrl();
        client = clientWithReadTimeout(Duration.ofSeconds(2));
    }

    @Test
    void parsesPriceAndCloseTimeWithoutLosingPrecision() {
        stubJson("{\"mins\":5,\"price\":\"612.34567890\",\"closeTime\":1694061154503}");

        PriceSnapshot result = client.fetchCurrentPrice();

        assertThat(result.symbol()).isEqualTo(SYMBOL);
        assertThat(result.price()).isEqualTo(new BigDecimal("612.34567890"));
        assertThat(result.closeTime()).isEqualTo(Instant.ofEpochMilli(1694061154503L));
        verify(getRequestedFor(urlPathEqualTo(AVG_PRICE_URI)).withQueryParam(SYMBOL_PARAM, equalTo(SYMBOL)));
    }

    @Test
    void rateLimitCarriesThePauseFromRetryAfterHeader() {
        stubFor(get(urlPathEqualTo(AVG_PRICE_URI)).willReturn(aResponse()
                .withStatus(429)
                .withHeader(RETRY_AFTER_HEADER, "10")));

        PriceSourceException error = failure();

        assertThat(error.getType()).isEqualTo(Type.RATE_LIMITED);
        assertThat(error.getRetryAfter()).isEqualTo(Duration.ofSeconds(10));
    }

    @Test
    void rateLimitWithoutHeaderCarriesDefaultPause() {
        stubFor(get(urlPathEqualTo(AVG_PRICE_URI)).willReturn(aResponse().withStatus(429)));

        PriceSourceException error = failure();

        assertThat(error.getType()).isEqualTo(Type.RATE_LIMITED);
        assertThat(error.getRetryAfter()).isEqualTo(DEFAULT_RETRY_AFTER);
    }

    @Test
    void rateLimitWithGarbageHeaderCarriesDefaultPause() {
        stubFor(get(urlPathEqualTo(AVG_PRICE_URI)).willReturn(aResponse()
                .withStatus(429)
                .withHeader(RETRY_AFTER_HEADER, "soon")));

        assertThat(failure().getRetryAfter()).isEqualTo(DEFAULT_RETRY_AFTER);
    }

    @Test
    void ipBanIsReportedSeparatelyWithItsPause() {
        stubFor(get(urlPathEqualTo(AVG_PRICE_URI)).willReturn(aResponse()
                .withStatus(418)
                .withHeader(RETRY_AFTER_HEADER, "120")));

        PriceSourceException error = failure();

        assertThat(error.getType()).isEqualTo(Type.IP_BANNED);
        assertThat(error.getRetryAfter()).isEqualTo(Duration.ofSeconds(120));
    }

    @Test
    void clientErrorAsksForNoPause() {
        stubFor(get(urlPathEqualTo(AVG_PRICE_URI)).willReturn(aResponse()
                .withStatus(400)
                .withBody("{\"code\":-1121,\"msg\":\"Invalid symbol.\"}")));

        PriceSourceException error = failure();

        assertThat(error.getType()).isEqualTo(Type.CLIENT_ERROR);
        assertThat(error.getMessage()).contains("Invalid symbol");
        assertThat(error.getRetryAfter()).isNull();
    }

    @Test
    void serverErrorAsksForNoPause() {
        stubFor(get(urlPathEqualTo(AVG_PRICE_URI)).willReturn(aResponse().withStatus(503)));

        PriceSourceException error = failure();

        assertThat(error.getType()).isEqualTo(Type.SERVER_ERROR);
        assertThat(error.getRetryAfter()).isNull();
    }

    @Test
    void malformedBodyIsInvalidResponse() {
        stubJson("not json");

        assertThat(failure().getType()).isEqualTo(Type.INVALID_RESPONSE);
    }

    @Test
    void missingFieldsAreInvalidResponse() {
        stubJson("{\"mins\":5}");

        assertThat(failure().getType()).isEqualTo(Type.INVALID_RESPONSE);
    }

    @Test
    void nonPositivePriceIsInvalidResponse() {
        stubJson("{\"mins\":5,\"price\":\"0.00000000\",\"closeTime\":1694061154503}");

        assertThat(failure().getType()).isEqualTo(Type.INVALID_RESPONSE);
    }

    @Test
    void readTimeoutIsNetworkError() {
        stubFor(get(urlPathEqualTo(AVG_PRICE_URI)).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody("{\"mins\":5,\"price\":\"1\",\"closeTime\":1}")
                .withFixedDelay(1500)));
        client = clientWithReadTimeout(Duration.ofMillis(300));

        assertThat(failure().getType()).isEqualTo(Type.NETWORK_ERROR);
    }

    private static void stubJson(String body) {
        stubFor(get(urlPathEqualTo(AVG_PRICE_URI)).willReturn(aResponse()
                .withHeader("Content-Type", "application/json")
                .withBody(body)));
    }

    private BinanceAvgPriceClient clientWithReadTimeout(Duration readTimeout) {
        BinanceClientProperties properties = new BinanceClientProperties(
                baseUrl, AVG_PRICE_URI, SYMBOL_PARAM, RETRY_AFTER_HEADER,
                429, 418, DEFAULT_RETRY_AFTER,
                Duration.ofSeconds(2), readTimeout);
        return new BinanceAvgPriceClient(
                new BinanceClientConfig().binanceRestClient(properties),
                properties, new TradingPairProperties(SYMBOL));
    }

    private PriceSourceException failure() {
        try {
            client.fetchCurrentPrice();
        } catch (PriceSourceException e) {
            return e;
        }
        throw new AssertionError("Expected PriceSourceException");
    }
}
