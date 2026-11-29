package by.kiok.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class TrendTest {

    @Test
    void endPriceHigherThanStartIsUpward() {
        assertThat(Trend.between(new BigDecimal("600.10"), new BigDecimal("600.11"))).isEqualTo(Trend.UPWARD);
    }

    @Test
    void endPriceLowerThanStartIsDownward() {
        assertThat(Trend.between(new BigDecimal("600.11"), new BigDecimal("600.10"))).isEqualTo(Trend.DOWNWARD);
    }

    @Test
    void equalPricesAreFlat() {
        assertThat(Trend.between(new BigDecimal("600.10"), new BigDecimal("600.10"))).isEqualTo(Trend.FLAT);
    }

    @Test
    void sameValueWithDifferentScaleIsFlat() {
        assertThat(Trend.between(new BigDecimal("1.0"), new BigDecimal("1.00"))).isEqualTo(Trend.FLAT);
    }
}
