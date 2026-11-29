package by.kiok.repository;

import by.kiok.domain.PriceEntity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PriceRepository extends JpaRepository<PriceEntity, Long> {

    /**
     * Idempotent insert: a snapshot with the same (symbol, source_close_time) is silently skipped
     * by the database, so repeated polls never create duplicates and never throw.
     * Needs a read-write transaction: call it through
     * {@link by.kiok.service.PriceStorageService}, which declares one.
     *
     * @return 1 if a row was inserted, 0 if the snapshot already existed
     */
    @Modifying
    @Query(value = """
            INSERT INTO price_record (symbol, price, source_close_time, fetched_at)
            VALUES (:symbol, :price, :sourceCloseTime, :fetchedAt)
            ON CONFLICT (symbol, source_close_time) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("symbol") String symbol,
                       @Param("price") BigDecimal price,
                       @Param("sourceCloseTime") Instant sourceCloseTime,
                       @Param("fetchedAt") Instant fetchedAt);

    Optional<PriceEntity> findFirstBySymbolOrderByFetchedAtDescIdDesc(String symbol);

    /**
     * Native on purpose: JPQL AVG returns Double, SQL AVG over NUMERIC returns NUMERIC (BigDecimal).
     * Empty when there are no rows in the period (AVG of nothing is NULL).
     */
    @Query(value = """
            SELECT AVG(price) FROM price_record
            WHERE symbol = :symbol AND fetched_at >= :fromTime AND fetched_at < :toTime
            """, nativeQuery = true)
    Optional<BigDecimal> findAveragePrice(@Param("symbol") String symbol,
                                          @Param("fromTime") Instant fromTime,
                                          @Param("toTime") Instant toTime);

    @Query("""
            SELECT p FROM PriceEntity p
            WHERE p.symbol = :symbol AND p.fetchedAt >= :fromTime AND p.fetchedAt < :toTime
            """)
    Page<PriceEntity> findPageInPeriod(@Param("symbol") String symbol,
                                       @Param("fromTime") Instant fromTime,
                                       @Param("toTime") Instant toTime,
                                       Pageable pageable);

    @Query("""
            SELECT p FROM PriceEntity p
            WHERE p.symbol = :symbol AND p.fetchedAt >= :fromTime AND p.fetchedAt < :toTime
            ORDER BY p.fetchedAt ASC, p.id ASC
            """)
    List<PriceEntity> findEarliestInPeriod(@Param("symbol") String symbol,
                                           @Param("fromTime") Instant fromTime,
                                           @Param("toTime") Instant toTime,
                                           Pageable limit);

    @Query("""
            SELECT p FROM PriceEntity p
            WHERE p.symbol = :symbol AND p.fetchedAt >= :fromTime AND p.fetchedAt < :toTime
            ORDER BY p.fetchedAt DESC, p.id DESC
            """)
    List<PriceEntity> findLatestInPeriod(@Param("symbol") String symbol,
                                         @Param("fromTime") Instant fromTime,
                                         @Param("toTime") Instant toTime,
                                         Pageable limit);
}
