package com.vhvedchenya.priceservice.controller.price;

import com.vhvedchenya.priceservice.dto.price.LatestPriceResponse;
import com.vhvedchenya.priceservice.service.price.PriceQueryService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.temporal.ChronoUnit;

@RestController
@RequestMapping("/api/v1/prices")
public class PriceController {

    private final PriceQueryService service;

    public PriceController(PriceQueryService service) {
        this.service = service;
    }

    @GetMapping("/latest")
    public ResponseEntity<LatestPriceResponse> latest() {
        return ResponseEntity.of(service.findLatest()
                .map(observation -> new LatestPriceResponse(
                        observation.getSymbol(),
                        observation.getPrice().toPlainString(),
                        observation.getFetchedAt().truncatedTo(ChronoUnit.SECONDS).toString()
                )));
    }
}
