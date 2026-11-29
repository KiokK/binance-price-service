package by.kiok.service.impl;

import by.kiok.config.ApiProperties;
import by.kiok.config.TradingPairProperties;
import by.kiok.domain.PriceEntity;
import by.kiok.domain.Trend;
import by.kiok.dto.AveragePriceResponse;
import by.kiok.dto.PricePageResponse;
import by.kiok.dto.PriceResponse;
import by.kiok.dto.TrendResponse;
import by.kiok.mapper.PriceMapper;
import by.kiok.repository.PriceRepository;
import by.kiok.service.PriceQueryService;
import by.kiok.exception.InvalidPagingException;
import by.kiok.exception.InvalidRequestedPeriodException;
import by.kiok.exception.PriceNotFoundException;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PriceQueryServiceImpl implements PriceQueryService {

    private static final Sort PAGE_SORT = Sort.by(Sort.Order.asc("fetchedAt"), Sort.Order.asc("id"));
    private static final Pageable SINGLE_RECORD = PageRequest.of(0, 1);

    private final PriceRepository priceRepository;
    private final PriceMapper priceMapper;
    private final TradingPairProperties tradingPair;
    private final ApiProperties apiProperties;

    @Override
    public PriceResponse getLatest() {
        return priceRepository.findFirstBySymbolOrderByFetchedAtDescIdDesc(symbol())
                .map(priceMapper::toResponse)
                .orElseThrow(() -> new PriceNotFoundException("No prices stored yet for " + symbol()));
    }

    @Override
    public AveragePriceResponse getAveragePrice(Instant from, Instant to) {
        validatePeriod(from, to);
        return priceRepository.findAveragePrice(symbol(), from, to)
                .map(priceMapper::toAverageResponse)
                .orElseThrow(PriceQueryServiceImpl::emptyPeriod);
    }

    @Override
    public PricePageResponse getPrices(Instant from, Instant to, int page, int size) {
        validatePeriod(from, to);
        validatePaging(page, size);
        return priceMapper.toPageResponse(
                priceRepository.findPageInPeriod(symbol(), from, to, PageRequest.of(page, size, PAGE_SORT)));
    }

    @Override
    public TrendResponse getTrend(Instant from, Instant to) {
        validatePeriod(from, to);
        PriceEntity first = priceRepository.findEarliestInPeriod(symbol(), from, to, SINGLE_RECORD)
                .stream().findFirst().orElseThrow(PriceQueryServiceImpl::emptyPeriod);
        PriceEntity last = priceRepository.findLatestInPeriod(symbol(), from, to, SINGLE_RECORD)
                .stream().findFirst().orElseThrow(PriceQueryServiceImpl::emptyPeriod);

        return priceMapper.toTrendResponse(symbol(), from, to, Trend.between(first.getPrice(), last.getPrice()));
    }

    private String symbol() {
        return tradingPair.symbol();
    }

    private static PriceNotFoundException emptyPeriod() {
        return new PriceNotFoundException("No prices found in the requested period");
    }

    private static void validatePeriod(Instant from, Instant to) {
        if (from.isAfter(to)) {
            throw new InvalidRequestedPeriodException("Parameter 'from' must not be after 'to'");
        }
    }

    private void validatePaging(int page, int size) {
        if (page < 0) {
            throw new InvalidPagingException("Parameter 'page' must be 0 or greater");
        }
        if (size < 1 || size > apiProperties.maxPageSize()) {
            throw new InvalidPagingException(
                    "Parameter 'size' must be between 1 and " + apiProperties.maxPageSize());
        }
    }
}
