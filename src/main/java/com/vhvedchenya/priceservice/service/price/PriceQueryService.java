package com.vhvedchenya.priceservice.service.price;

import com.vhvedchenya.priceservice.model.price.PriceObservation;
import com.vhvedchenya.priceservice.repository.price.PriceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Service
public class PriceQueryService {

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
}
