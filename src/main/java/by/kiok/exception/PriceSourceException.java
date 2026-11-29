package by.kiok.exception;

import java.time.Duration;
import lombok.Getter;

/** The price source (e.g. Binance) did not give a price. The type tells the caller what happened. */
@Getter
public class PriceSourceException extends RuntimeException {

    public enum Type {
        /** Request rate limit exceeded: do not call the source again for {@code retryAfter}. */
        RATE_LIMITED,
        /** IP banned for ignoring the rate limit: do not call the source again for {@code retryAfter}. */
        IP_BANNED,
        /** Other 4xx (invalid symbol, region restriction, ...): retrying will not help. */
        CLIENT_ERROR,
        /** 5xx on the source's side: the next scheduled poll is the retry. */
        SERVER_ERROR,
        /** Connection problem or timeout: the next scheduled poll is the retry. */
        NETWORK_ERROR,
        /** 2xx response that could not be parsed or holds unusable values. */
        INVALID_RESPONSE
    }

    private final Type type;

    /** Pause the source asks us to keep; {@code null} when it asks for none. */
    private final Duration retryAfter;

    public PriceSourceException(Type type, String message) {
        this(type, message, null, null);
    }

    public PriceSourceException(Type type, String message, Throwable cause) {
        this(type, message, null, cause);
    }

    public PriceSourceException(Type type, String message, Duration retryAfter) {
        this(type, message, retryAfter, null);
    }

    private PriceSourceException(Type type, String message, Duration retryAfter, Throwable cause) {
        super(message, cause);
        this.type = type;
        this.retryAfter = retryAfter;
    }
}
