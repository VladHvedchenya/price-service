package com.vhvedchenya.priceservice.service.price;

import com.vhvedchenya.priceservice.client.binance.BinanceClient;
import com.vhvedchenya.priceservice.model.price.PriceObservation;
import com.vhvedchenya.priceservice.repository.price.PriceRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;

@Service
public class PriceCollectionService {

    private final BinanceClient binanceClient;
    private final PriceRepository repository;
    private final Clock clock;
    private final String symbol;

    public PriceCollectionService(
            BinanceClient binanceClient,
            PriceRepository repository,
            Clock clock,
            @Value("${binance.symbol:BNBUSDT}") String symbol
    ) {
        this.binanceClient = binanceClient;
        this.repository = repository;
        this.clock = clock;
        this.symbol = symbol;
    }

    public void collectPrice() {
        BigDecimal price = binanceClient.fetchAveragePrice(symbol);
        Instant fetchedAt = clock.instant();
        repository.save(new PriceObservation(symbol, price, fetchedAt));
    }
}
