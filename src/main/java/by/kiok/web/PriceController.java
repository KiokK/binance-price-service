package by.kiok.web;

import by.kiok.dto.AveragePriceResponse;
import by.kiok.dto.PricePageResponse;
import by.kiok.dto.PriceResponse;
import by.kiok.dto.TrendResponse;
import by.kiok.service.PriceQueryService;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/prices")
@RequiredArgsConstructor
public class PriceController {

    private final PriceQueryService priceQueryService;

    @GetMapping("/latest")
    public PriceResponse getLatest() {
        return priceQueryService.getLatest();
    }

    @GetMapping("/average")
    public AveragePriceResponse getAverage(@RequestParam("from") Instant from,
                                           @RequestParam("to") Instant to) {
        return priceQueryService.getAveragePrice(from, to);
    }

    @GetMapping
    public PricePageResponse getPrices(@RequestParam("from") Instant from,
                                       @RequestParam("to") Instant to,
                                       @RequestParam(name = "page", defaultValue = "0") int page,
                                       @RequestParam(name = "size", defaultValue = "${api.default-page-size}") int size) {
        return priceQueryService.getPrices(from, to, page, size);
    }

    @GetMapping("/trend")
    public TrendResponse getTrend(@RequestParam("from") Instant from,
                                  @RequestParam("to") Instant to) {
        return priceQueryService.getTrend(from, to);
    }
}
