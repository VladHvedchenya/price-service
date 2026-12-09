package com.vhvedchenya.priceservice.binance.client;

import java.math.BigDecimal;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

@Component
public class BinanceClient {

    private final RestClient restClient;

    public BinanceClient(
            RestClient.Builder builder,
            @Value("${binance.base-url:https://api.binance.com}") String baseUrl
    ) {
        this.restClient = builder.baseUrl(baseUrl).build();
    }

    public BigDecimal fetchAveragePrice(String symbol) {
        AveragePriceResponse response = restClient.get()
                .uri("/api/v3/avgPrice?symbol={symbol}", symbol)
                .retrieve()
                .body(AveragePriceResponse.class);

        if (response == null || response.price() == null) {
            throw new IllegalStateException("Binance response is missing the price");
        }

        return new BigDecimal(response.price());
    }

    private record AveragePriceResponse(String price) {
    }
}
