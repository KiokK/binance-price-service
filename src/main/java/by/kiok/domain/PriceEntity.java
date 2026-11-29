package by.kiok.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@Entity
@Table(name = "price_record")
public class PriceEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "symbol", nullable = false, length = 32)
    private String symbol;

    @Column(name = "price", nullable = false, precision = 38, scale = 18)
    private BigDecimal price;

    @Column(name = "source_close_time", nullable = false)
    private Instant sourceCloseTime;

    @Column(name = "fetched_at", nullable = false)
    private Instant fetchedAt;

    public PriceEntity(String symbol, BigDecimal price, Instant sourceCloseTime, Instant fetchedAt) {
        this.symbol = symbol;
        this.price = price;
        this.sourceCloseTime = sourceCloseTime;
        this.fetchedAt = fetchedAt;
    }
}
