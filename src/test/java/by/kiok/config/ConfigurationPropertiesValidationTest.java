package by.kiok.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ConfigurationPropertiesValidationTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner();

    @EnableConfigurationProperties(ApiProperties.class)
    static class ApiConfig {
    }

    @EnableConfigurationProperties(PollingProperties.class)
    static class PollingConfig {
    }

    @EnableConfigurationProperties(TradingPairProperties.class)
    static class TradingPairConfig {
    }

    @EnableConfigurationProperties(BinanceClientProperties.class)
    static class BinanceClientConfiguration {
    }

    @Test
    void apiConfig_apiPropertiesAreAcceptedWhenDefaultSizeFitsTheMaximum() {
        runner.withUserConfiguration(ApiConfig.class)
                .withPropertyValues("api.default-page-size=20", "api.max-page-size=100")
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void apiConfig_defaultPageSizeAboveTheMaximumFailsStartup() {
        runner.withUserConfiguration(ApiConfig.class)
                .withPropertyValues("api.default-page-size=200", "api.max-page-size=100")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void apiConfig_zeroMaximumPageSizeFailsStartup() {
        runner.withUserConfiguration(ApiConfig.class)
                .withPropertyValues("api.default-page-size=1", "api.max-page-size=0")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void pollingConfig_pollingIntervalIsParsedAsIsoDuration() {
        runner.withUserConfiguration(PollingConfig.class)
                .withPropertyValues("binance.polling.enabled=true", "binance.polling.interval=PT30S")
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(PollingProperties.class).interval())
                            .isEqualTo(java.time.Duration.ofSeconds(30));
                });
    }

    @Test
    void pollingConfig_missingPollingIntervalFailsStartup() {
        runner.withUserConfiguration(PollingConfig.class)
                .withPropertyValues("binance.polling.enabled=true")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void pollingConfig_notIsoPollingIntervalFailsStartup() {
        runner.withUserConfiguration(PollingConfig.class)
                .withPropertyValues("binance.polling.enabled=true", "binance.polling.interval=every-30-seconds")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void tradingPairConfig_blankSymbolFailsStartup() {
        runner.withUserConfiguration(TradingPairConfig.class)
                .withPropertyValues("trading.symbol=")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void binanceClientConfiguration_completeBinanceClientPropertiesAreAccepted() {
        runner.withUserConfiguration(BinanceClientConfiguration.class)
                .withPropertyValues(clientProperties("http://localhost"))
                .run(context -> assertThat(context).hasNotFailed());
    }

    @Test
    void binanceClientConfiguration_blankBinanceBaseUrlFailsStartup() {
        runner.withUserConfiguration(BinanceClientConfiguration.class)
                .withPropertyValues(clientProperties(""))
                .run(context -> assertThat(context).hasFailed());
    }

    private static String[] clientProperties(String baseUrl) {
        return new String[] {
                "binance.client.base-url=" + baseUrl,
                "binance.client.avg-price-uri=/api/v3/avgPrice",
                "binance.client.symbol-param=symbol",
                "binance.client.retry-after-header=Retry-After",
                "binance.client.rate-limit-status-code=429",
                "binance.client.ip-ban-status-code=418",
                "binance.client.default-retry-after=PT60S",
                "binance.client.connect-timeout=PT2S",
                "binance.client.read-timeout=PT5S"
        };
    }
}
