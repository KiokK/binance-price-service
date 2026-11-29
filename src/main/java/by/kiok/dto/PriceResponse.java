package by.kiok.dto;

import by.kiok.utils.DateTimeFormats;
import com.fasterxml.jackson.annotation.JsonFormat;
import java.time.Instant;

public record PriceResponse(
        String symbol,
        String price,

        @JsonFormat(pattern = DateTimeFormats.ISO_UTC_SECONDS, timezone = "UTC")
        Instant fetchedAt) {
}
