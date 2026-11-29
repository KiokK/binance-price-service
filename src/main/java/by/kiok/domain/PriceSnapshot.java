package by.kiok.domain;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Average price of a trading pair as reported by the price source.
 *
 * @param symbol    trading pair
 * @param price     average price
 * @param closeTime moment of the last recalculation of the average on the source's side
 */
public record PriceSnapshot(
        String symbol,
        BigDecimal price,
        Instant closeTime) {
}
