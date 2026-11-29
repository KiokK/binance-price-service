package by.kiok.client;

import by.kiok.domain.PriceSnapshot;
import by.kiok.exception.PriceSourceException;

/**
 * Port to the place the prices come from. The application core depends on this interface,
 * not on Binance: the Binance client is just one adapter.
 */
public interface PriceSource {

    /**
     * @throws PriceSourceException if the price could not be obtained;
     */
    PriceSnapshot fetchCurrentPrice();
}
