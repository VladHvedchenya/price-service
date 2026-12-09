package com.vhvedchenya.priceservice.dto.price;

public record LatestPriceResponse(String symbol, String price, String fetchedAt) {
}
