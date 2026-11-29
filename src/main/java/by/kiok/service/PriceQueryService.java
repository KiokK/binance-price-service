package by.kiok.service;

import by.kiok.dto.AveragePriceResponse;
import by.kiok.dto.PricePageResponse;
import by.kiok.dto.PriceResponse;
import by.kiok.dto.TrendResponse;
import by.kiok.exception.InvalidPagingException;
import by.kiok.exception.PriceNotFoundException;
import by.kiok.exception.InvalidRequestedPeriodException;

import java.time.Instant;

/**
 * Read side of the service: answers queries about stored prices.
 * Returns ready-to-send DTOs, JPA entities never leave this layer.
 * All periods are half-open: [from, to).
 */
public interface PriceQueryService {

    /**
     * @throws PriceNotFoundException if nothing has been stored yet
     */
    PriceResponse getLatest();

    /**
     * @throws InvalidRequestedPeriodException if {@code from} is after {@code to}
     * @throws PriceNotFoundException if the period has no records
     */
    AveragePriceResponse getAveragePrice(Instant from, Instant to);

    /**
     * Records of the period ordered by fetch time (oldest first).
     *
     * @param page zero-based page number
     * @throws InvalidRequestedPeriodException if {@code from} is after {@code to}
     * @throws InvalidPagingException if the page or the size is not valid
     */
    PricePageResponse getPrices(Instant from, Instant to, int page, int size);

    /**
     * Compares the first and the last price of the period.
     * A period with a single record is FLAT.
     *
     * @throws InvalidRequestedPeriodException if {@code from} is after {@code to}
     * @throws PriceNotFoundException if the period has no records
     */
    TrendResponse getTrend(Instant from, Instant to);
}
