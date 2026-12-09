package com.vhvedchenya.priceservice.dto.price;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.vhvedchenya.priceservice.model.price.PriceTrend;

import java.time.Instant;

public record PriceTrendResponse(
        String symbol,
        @JsonProperty("start_date") Instant startDate,
        @JsonProperty("end_date") Instant endDate,
        PriceTrend.Direction trend
) {
}
