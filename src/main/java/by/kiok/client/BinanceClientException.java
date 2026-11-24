package by.kiok.client;

import java.time.Duration;

/** Any failure from Binance */
public class BinanceClientException extends RuntimeException {

    public enum Type {
        /** Request rate limit exceeded: stop polling for {@code retryAfter}. */
        RATE_LIMITED,
        /** IP banned for ignoring the rate limit: stop polling for {@code retryAfter}. */
        IP_BANNED,
        /** Polling is skipped because an earlier rate-limit pause is still active. */
        PAUSED,
        /** Other 4xx (invalid symbol, region restriction, ...): retrying will not help. */
        CLIENT_ERROR,
        /** 5xx on Binance's side: the next scheduled poll is the retry. */
        SERVER_ERROR,
        /** Connection problem or timeout: the next scheduled poll is the retry. */
        NETWORK_ERROR,
        /** 2xx response that could not be parsed or has missing fields. */
        INVALID_RESPONSE
    }

    private final Type type;
    private final transient Duration retryAfter;

    public BinanceClientException(Type type, String message) {
        this(type, message, null, null);
    }

    public BinanceClientException(Type type, String message, Throwable cause) {
        this(type, message, null, cause);
    }

    public BinanceClientException(Type type, String message, Duration retryAfter) {
        this(type, message, retryAfter, null);
    }

    private BinanceClientException(Type type, String message, Duration retryAfter, Throwable cause) {
        super(message, cause);
        this.type = type;
        this.retryAfter = retryAfter;
    }

    public Type getType() {
        return type;
    }

    /** Pause requested by Binance (or remaining pause); {@code null} for errors that carry none. */
    public Duration getRetryAfter() {
        return retryAfter;
    }
}
