package by.kiok.client;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Average price snapshot received from Binance.
 *
 * @param symbol    trading pair that was requested
 * @param price     average price
 * @param closeTime time of the last average price recalculation on Binance's side
 */
public record AvgPrice(String symbol, BigDecimal price, Instant closeTime) {
}
