package by.kiok.client;

import by.kiok.client.BinanceClientException.Type;
import by.kiok.config.BinanceProperties;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Calls Binance {@link AvgPrice} or translates every failure into a {@link BinanceClientException}
 */
@Component
public class BinanceAvgPriceClient {

    private static final Logger log = LoggerFactory.getLogger(BinanceAvgPriceClient.class);
    private static final int MAX_LOGGED_BODY_LENGTH = 200;

    private final RestClient restClient;
    private final BinanceProperties properties;
    private final BinanceRateLimitGuard rateLimitGuard;

    public BinanceAvgPriceClient(RestClient binanceRestClient,
                                 BinanceProperties properties,
                                 BinanceRateLimitGuard rateLimitGuard) {
        this.restClient = binanceRestClient;
        this.properties = properties;
        this.rateLimitGuard = rateLimitGuard;
    }

    public AvgPrice fetchAvgPrice() {
        if (rateLimitGuard.isPaused()) {
            throw new BinanceClientException(Type.PAUSED,
                    "Binance polling is paused by an earlier rate-limit response",
                    rateLimitGuard.remainingPause());
        }

        BinanceAvgPriceResponse body;
        try {
            body = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(properties.avgPriceUri())
                            .queryParam(properties.symbolParam(), properties.symbol())
                            .build())
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw toException(response);
                    })
                    .body(BinanceAvgPriceResponse.class);
        } catch (ResourceAccessException e) {
            throw new BinanceClientException(Type.NETWORK_ERROR, "Binance is unreachable: " + e.getMessage(), e);
        } catch (RestClientException e) {
            throw new BinanceClientException(Type.INVALID_RESPONSE,
                    "Cannot read Binance response: " + e.getMessage(), e);
        }

        AvgPrice avgPrice = toAvgPrice(body);
        log.debug("Fetched {} average price {} (closeTime {})",
                avgPrice.symbol(), avgPrice.price(), avgPrice.closeTime());
        return avgPrice;
    }

    private AvgPrice toAvgPrice(BinanceAvgPriceResponse body) {
        if (body == null || body.price() == null || body.closeTime() == null) {
            throw new BinanceClientException(Type.INVALID_RESPONSE,
                    "Binance response has no price or closeTime");
        }
        return new AvgPrice(properties.symbol(), body.price(), Instant.ofEpochMilli(body.closeTime()));
    }

    private BinanceClientException toException(ClientHttpResponse response) throws IOException {
        HttpStatusCode statusCode = response.getStatusCode();
        int status = statusCode.value();
        String details = "HTTP " + status + ", body: " + readBody(response);

        if (status == properties.rateLimitStatusCode()) {
            Duration pause = retryAfter(response);
            rateLimitGuard.setOptimalPauseFor(pause);
            return new BinanceClientException(Type.RATE_LIMITED,
                    "Binance rate limit exceeded (" + details + "), pausing for " + pause, pause);
        }
        if (status == properties.ipBanStatusCode()) {
            Duration pause = retryAfter(response);
            rateLimitGuard.setOptimalPauseFor(pause);
            return new BinanceClientException(Type.IP_BANNED,
                    "IP banned by Binance (" + details + "), pausing for " + pause, pause);
        }
        if (statusCode.is5xxServerError()) {
            return new BinanceClientException(Type.SERVER_ERROR, "Binance server error (" + details + ")");
        }
        return new BinanceClientException(Type.CLIENT_ERROR, "Binance rejected the request (" + details + ")");
    }

    private String readBody(ClientHttpResponse response) {
        try {
            String body = StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8);
            return body.length() > MAX_LOGGED_BODY_LENGTH ? body.substring(0, MAX_LOGGED_BODY_LENGTH) + "..." : body;
        } catch (IOException e) {
            return "<unreadable>";
        }
    }

    private Duration retryAfter(ClientHttpResponse response) {
        String value = response.getHeaders().getFirst(properties.retryAfterHeader());
        if (value == null) {
            return properties.defaultRetryAfter();
        }
        try {
            long seconds = Long.parseLong(value.trim());
            if (seconds > 0) {
                return Duration.ofSeconds(seconds);
            }
        } catch (NumberFormatException e) {
            log.warn("Unparsable {} header value '{}', using default pause", properties.retryAfterHeader(), value);
        }
        return properties.defaultRetryAfter();
    }

}
