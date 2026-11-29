package by.kiok.integration;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.getRequestedFor;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import by.kiok.config.BinanceClientProperties;
import by.kiok.domain.PriceEntity;
import by.kiok.repository.PriceRepository;
import com.github.tomakehurst.wiremock.client.MappingBuilder;
import com.github.tomakehurst.wiremock.stubbing.Scenario;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

/**
 * The whole polling chain with the real scheduler: scheduler, Binance client, rate-limit guard,
 * storage and database.
 *
 * Binance is a WireMock that fails first and recovers afterwards.
 * Each test uses its own Binance closeTime, so tests never see each other's rows.
 */
@SpringBootTest(properties = {
        "binance.polling.enabled=true",
        "binance.polling.interval=PT0.2S",
        "binance.client.default-retry-after=PT1S"
})
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_CLASS)
class PricePollingIntegrationTest extends AbstractIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);
    private static final String PRICE = "612.34567890";

    @Autowired
    private PriceRepository repository;

    @Autowired
    private BinanceClientProperties binanceProperties;

    @BeforeEach
    void resetBinance() {
        BINANCE.resetAll();
    }

    @Test
    void schedulerSurvivesRateLimitAndStoresPriceAfterThePause() {
        long closeTime = 1_700_000_001_000L;
        stubFailureThenSuccess(
                aResponse().withStatus(binanceProperties.rateLimitStatusCode())
                        .withHeader(binanceProperties.retryAfterHeader(), "1"),
                closeTime);

        await().atMost(TIMEOUT).until(() -> recordsWithCloseTime(closeTime).size() == 1);

        PriceEntity stored = recordsWithCloseTime(closeTime).get(0);
        assertThat(stored.getPrice()).isEqualByComparingTo(new BigDecimal(PRICE));
        assertThat(stored.getFetchedAt()).isNotNull();
    }

    @Test
    void schedulerSurvivesServerErrorAndStoresPriceOnTheNextTick() {
        long closeTime = 1_700_000_002_000L;
        stubFailureThenSuccess(aResponse().withStatus(503), closeTime);

        await().atMost(TIMEOUT).until(() -> recordsWithCloseTime(closeTime).size() == 1);
    }

    @Test
    void sameSnapshotReturnedRepeatedlyIsStoredOnlyOnce() {
        long closeTime = 1_700_000_003_000L;
        BINANCE.stubFor(avgPriceRequest().willReturn(okJson(body(closeTime))));

        await().atMost(TIMEOUT).until(() -> BINANCE.findAll(getRequestedFor(avgPriceUrl())).size() >= 4);

        assertThat(recordsWithCloseTime(closeTime)).hasSize(1);
    }

    private void stubFailureThenSuccess(com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder failure,
                                        long closeTime) {
        String scenario = "failure-then-success-" + closeTime;
        BINANCE.stubFor(avgPriceRequest()
                .inScenario(scenario).whenScenarioStateIs(Scenario.STARTED)
                .willReturn(failure)
                .willSetStateTo("recovered"));
        BINANCE.stubFor(avgPriceRequest()
                .inScenario(scenario).whenScenarioStateIs("recovered")
                .willReturn(okJson(body(closeTime))));
    }

    private MappingBuilder avgPriceRequest() {
        return get(avgPriceUrl());
    }

    private com.github.tomakehurst.wiremock.matching.UrlPathPattern avgPriceUrl() {
        return urlPathEqualTo(binanceProperties.avgPriceUri());
    }

    private static String body(long closeTime) {
        return "{\"mins\":5,\"price\":\"" + PRICE + "\",\"closeTime\":" + closeTime + "}";
    }

    private List<PriceEntity> recordsWithCloseTime(long closeTime) {
        Instant expected = Instant.ofEpochMilli(closeTime);
        return repository.findAll().stream()
                .filter(record -> record.getSourceCloseTime().equals(expected))
                .toList();
    }
}
