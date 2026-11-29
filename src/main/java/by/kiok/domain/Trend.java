package by.kiok.domain;

import java.math.BigDecimal;

public enum Trend {
    UPWARD,
    DOWNWARD,
    FLAT;

    public static Trend between(BigDecimal startPrice, BigDecimal endPrice) {
        int comparison = endPrice.compareTo(startPrice);
        if (comparison > 0) {
            return UPWARD;
        }
        if (comparison < 0) {
            return DOWNWARD;
        }
        return FLAT;
    }
}
