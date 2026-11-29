package by.kiok.service;

import by.kiok.domain.PriceSnapshot;
import java.time.Instant;

/** Write side of the service: stores price snapshots. */
public interface PriceStorageService {

    /**
     * Stores the snapshot in its own short transaction (one INSERT).
     * A snapshot that is already stored (same symbol and source closeTime) is skipped without an error.
     *
     * @return true if a new record was stored, false if the snapshot already existed
     */
    boolean saveIfAbsent(PriceSnapshot snapshot, Instant fetchedAt);
}
