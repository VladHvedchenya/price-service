package com.vhvedchenya.priceservice.dto.price;

import java.util.List;

public record PriceHistoryResponse(
        List<PriceResponse> items,
        int page,
        int size,
        long totalElements,
        boolean hasNext
) {
}
