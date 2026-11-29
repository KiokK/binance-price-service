package by.kiok.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.math.BigDecimal;

@JsonIgnoreProperties(ignoreUnknown = true)
record BinanceAvgPriceResponse(
        Integer mins,
        BigDecimal price,
        Long closeTime) {
}
