package by.kiok.service.impl;

import by.kiok.domain.PriceSnapshot;
import by.kiok.repository.PriceRepository;
import java.time.Instant;

import by.kiok.service.PriceStorageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PriceStorageServiceImpl implements PriceStorageService {

    private final PriceRepository priceRepository;

    @Override
    @Transactional
    public boolean saveIfAbsent(PriceSnapshot snapshot, Instant fetchedAt) {
        int inserted = priceRepository.insertIfAbsent(
                snapshot.symbol(), snapshot.price(), snapshot.closeTime(), fetchedAt);
        return inserted > 0;
    }
}
