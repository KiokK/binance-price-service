package by.kiok.client;

import by.kiok.config.BinanceClientProperties;
import by.kiok.config.TradingPairProperties;
import by.kiok.domain.PriceSnapshot;
import by.kiok.exception.PriceSourceException;
import by.kiok.exception.PriceSourceException.Type;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
@RequiredArgsConstructor
public class BinanceAvgPriceClient implements PriceSource {

    private static final int MAX_LOGGED_BODY_LENGTH = 200;

    private final RestClient restClient;
    private final BinanceClientProperties properties;
    private final TradingPairProperties tradingPairProperties;

    @Override
    public PriceSnapshot fetchCurrentPrice() {
        BinanceAvgPriceResponse body;
        try {
            body = restClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(properties.avgPriceUri())
                            .queryParam(properties.symbolParam(), tradingPairProperties.symbol())
                            .build())
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (request, response) -> {
                        throw toException(response);
                    })
                    .body(BinanceAvgPriceResponse.class);
        } catch (ResourceAccessException e) {
            throw new PriceSourceException(Type.NETWORK_ERROR, "Binance is unreachable: " + e.getMessage(), e);
        } catch (RestClientException e) {
            throw new PriceSourceException(Type.INVALID_RESPONSE,
                    "Cannot read Binance response: " + e.getMessage(), e);
        }

        PriceSnapshot snapshot = toSnapshot(body);
        log.debug("Fetched {} average price {} (closeTime {})",
                snapshot.symbol(), snapshot.price(), snapshot.closeTime());
        return snapshot;
    }

    private PriceSnapshot toSnapshot(BinanceAvgPriceResponse body) {
        if (body == null || body.price() == null || body.closeTime() == null) {
            throw new PriceSourceException(Type.INVALID_RESPONSE, "Binance response has no price or closeTime");
        }
        if (body.price().signum() <= 0) {
            throw new PriceSourceException(Type.INVALID_RESPONSE,
                    "Binance response has a non-positive price: " + body.price());
        }
        return new PriceSnapshot(tradingPairProperties.symbol(), body.price(), Instant.ofEpochMilli(body.closeTime()));
    }

    private PriceSourceException toException(ClientHttpResponse response) throws IOException {
        HttpStatusCode statusCode = response.getStatusCode();
        int status = statusCode.value();
        String details = "HTTP " + status + ", body: " + readBody(response);

        if (status == properties.rateLimitStatusCode()) {
            Duration pause = retryAfter(response);
            return new PriceSourceException(Type.RATE_LIMITED,
                    "Binance rate limit exceeded (" + details + "), asked to wait " + pause, pause);
        }
        if (status == properties.ipBanStatusCode()) {
            Duration pause = retryAfter(response);
            return new PriceSourceException(Type.IP_BANNED,
                    "IP banned by Binance (" + details + "), asked to wait " + pause, pause);
        }
        if (statusCode.is5xxServerError()) {
            return new PriceSourceException(Type.SERVER_ERROR, "Binance server error (" + details + ")");
        }
        return new PriceSourceException(Type.CLIENT_ERROR, "Binance rejected the request (" + details + ")");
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
