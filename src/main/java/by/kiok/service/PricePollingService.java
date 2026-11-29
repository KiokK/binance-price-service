package by.kiok.service;

import by.kiok.exception.PriceSourceException;

public interface PricePollingService {

    /**
     * Does nothing while a pause requested by the source is active. If the source asks for a pause
     * in its failure, the pause is remembered before the failure is rethrown.
     *
     * @throws PriceSourceException if the price could not be obtained
     */
    PollResult fetchAndStore();
}
