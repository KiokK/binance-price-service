package by.kiok.dto;

import by.kiok.domain.Trend;
import by.kiok.utils.DateTimeFormats;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.Instant;

public record TrendResponse(
        String symbol,

        @JsonProperty("start_date")
        @JsonFormat(pattern = DateTimeFormats.ISO_UTC_SECONDS, timezone = "UTC")
        Instant startDate,

        @JsonProperty("end_date")
        @JsonFormat(pattern = DateTimeFormats.ISO_UTC_SECONDS, timezone = "UTC")
        Instant endDate,

        Trend trend) {
}
