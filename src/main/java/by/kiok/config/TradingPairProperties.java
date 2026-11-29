package by.kiok.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * @param symbol trading pair, e.g. BNBUSDT
 */
@Validated
@ConfigurationProperties(prefix = "trading")
public record TradingPairProperties(@NotBlank String symbol) {
}
