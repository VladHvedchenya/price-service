package com.vhvedchenya.priceservice.model.price;

public record PriceTrend(String symbol, Direction direction) {

    public enum Direction {
        UPWARD, DOWNWARD, FLAT
    }
}
