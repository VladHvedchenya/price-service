package com.vhvedchenya.priceservice.service.price;

import com.vhvedchenya.priceservice.model.price.PriceObservation;
import com.vhvedchenya.priceservice.model.price.PriceTrend;
import com.vhvedchenya.priceservice.repository.price.PriceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

@Service
public class PriceQueryService {

    private static final Sort NEWEST_FIRST = Sort.by(Sort.Direction.DESC, "fetchedAt", "id");

    private final PriceRepository repository;
    private final String symbol;

    public PriceQueryService(
            PriceRepository repository,
            @Value("${binance.symbol:BNBUSDT}") String symbol
    ) {
        this.repository = repository;
        this.symbol = symbol;
    }

    public Optional<PriceObservation> findLatest() {
        return repository.findFirstBySymbolOrderByFetchedAtDescIdDesc(symbol);
    }

    public Optional<BigDecimal> findAverage(Instant from, Instant to) {
        return repository.findAveragePrice(symbol, from, to);
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Page<PriceObservation> findHistory(Instant from, Instant to, int page, int size) {
        return repository.findBySymbolAndFetchedAtBetween(symbol, from, to, PageRequest.of(page, size, NEWEST_FIRST));
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public Optional<PriceTrend> findTrend(Instant from, Instant to) {
        return repository.findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtAscIdAsc(symbol, from, to)
                .flatMap(first -> repository
                        .findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtDescIdDesc(symbol, from, to)
                        .map(last -> new PriceTrend(symbol, comparePrices(first.getPrice(), last.getPrice()))));
    }

    private PriceTrend.Direction comparePrices(BigDecimal first, BigDecimal last) {
        int comparison = last.compareTo(first);
        if (comparison > 0) {
            return PriceTrend.Direction.UPWARD;
        }
        if (comparison < 0) {
            return PriceTrend.Direction.DOWNWARD;
        }
        return PriceTrend.Direction.FLAT;
    }
}
