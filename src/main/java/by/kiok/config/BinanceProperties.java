package by.kiok.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Binance API properties
 *
 * @param baseUrl             Binance API host, e.g. the production host or a WireMock URL in tests
 * @param avgPriceUri         path of the average price endpoint
 * @param symbolParam         name of the query parameter that carries the trading pair
 * @param retryAfterHeader    name of the response header with the pause requested by Binance
 * @param rateLimitStatusCode HTTP status meaning "request rate limit exceeded" (back off)
 * @param ipBanStatusCode     HTTP status meaning "IP auto-banned for continuing after rate limit" (longer pause)
 * @param defaultRetryAfter   pause used when a rate-limit response carries no usable Retry-After header
 * @param symbol              trading pair to poll
 * @param pollInterval        scheduler interval (ISO-8601 duration, e.g. PT30S)
 * @param connectTimeout      HTTP connect timeout
 * @param readTimeout         HTTP read timeout
 */
@Validated
@ConfigurationProperties(prefix = "binance")
public record BinanceProperties(
        @NotBlank String baseUrl,
        @NotBlank String avgPriceUri,
        @NotBlank String symbolParam,
        @NotBlank String retryAfterHeader,
        @Min(100) @Max(599) int rateLimitStatusCode,
        @Min(100) @Max(599) int ipBanStatusCode,
        @NotNull Duration defaultRetryAfter,
        @NotBlank String symbol,
        @NotNull Duration pollInterval,
        @NotNull Duration connectTimeout,
        @NotNull Duration readTimeout) {
}
