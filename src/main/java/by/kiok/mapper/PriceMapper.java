package by.kiok.mapper;

import by.kiok.domain.PriceEntity;
import by.kiok.domain.Trend;
import by.kiok.dto.AveragePriceResponse;
import by.kiok.dto.PricePageResponse;
import by.kiok.dto.PriceResponse;
import by.kiok.dto.TrendResponse;
import java.math.BigDecimal;
import java.time.Instant;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;
import org.springframework.data.domain.Page;

@Mapper(componentModel = "spring")
public interface PriceMapper {

    @Mapping(target = "price", source = "price", qualifiedByName = "plainPrice")
    PriceResponse toResponse(PriceEntity priceEntity);

    default PricePageResponse toPageResponse(Page<PriceEntity> pageOfEntities) {
        return new PricePageResponse(
                pageOfEntities.getContent().stream().map(this::toResponse).toList(),
                pageOfEntities.getNumber(),
                pageOfEntities.getSize(),
                pageOfEntities.getTotalElements(),
                pageOfEntities.hasNext());
    }

    default AveragePriceResponse toAverageResponse(BigDecimal averagePrice) {
        return new AveragePriceResponse(averagePrice.stripTrailingZeros());
    }

    default TrendResponse toTrendResponse(String symbol, Instant from, Instant to, Trend trend) {
        return new TrendResponse(symbol, from, to, trend);
    }

    @Named("plainPrice")
    default String plainPrice(BigDecimal price) {
        return price.stripTrailingZeros().toPlainString();
    }
}
