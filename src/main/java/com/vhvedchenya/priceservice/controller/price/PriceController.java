package com.vhvedchenya.priceservice.controller.price;

import com.vhvedchenya.priceservice.dto.price.AveragePriceResponse;
import com.vhvedchenya.priceservice.dto.price.PriceHistoryResponse;
import com.vhvedchenya.priceservice.dto.price.PriceResponse;
import com.vhvedchenya.priceservice.dto.price.PriceTrendResponse;
import com.vhvedchenya.priceservice.model.price.PriceObservation;
import com.vhvedchenya.priceservice.service.price.PriceQueryService;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@RestController
@RequestMapping("/api/v1/prices")
public class PriceController {

    private static final int MAX_PAGE_SIZE = 100;

    private final PriceQueryService service;

    public PriceController(PriceQueryService service) {
        this.service = service;
    }

    @GetMapping("/latest")
    public ResponseEntity<PriceResponse> latest() {
        return ResponseEntity.of(service.findLatest().map(this::toPriceResponse));
    }

    @GetMapping("/average")
    public ResponseEntity<AveragePriceResponse> average(
            @RequestParam("from") Instant from,
            @RequestParam("to") Instant to
    ) {
        validatePeriod(from, to);
        return ResponseEntity.of(service.findAverage(from, to).map(AveragePriceResponse::new));
    }

    @GetMapping
    public PriceHistoryResponse history(
            @RequestParam("from") Instant from,
            @RequestParam("to") Instant to,
            @RequestParam(name = "page", defaultValue = "0") int page,
            @RequestParam(name = "size", defaultValue = "20") int size
    ) {
        validatePeriod(from, to);
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE || (long) page * size > Integer.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid page or size");
        }

        Page<PriceObservation> observations = service.findHistory(from, to, page, size);
        return new PriceHistoryResponse(
                observations.map(this::toPriceResponse).getContent(),
                observations.getNumber(),
                observations.getSize(),
                observations.getTotalElements(),
                observations.hasNext()
        );
    }

    @GetMapping("/trend")
    public ResponseEntity<PriceTrendResponse> trend(
            @RequestParam("from") Instant from,
            @RequestParam("to") Instant to
    ) {
        validatePeriod(from, to);
        return ResponseEntity.of(service.findTrend(from, to)
                .map(trend -> new PriceTrendResponse(trend.symbol(), from, to, trend.direction())));
    }

    private void validatePeriod(Instant from, Instant to) {
        if (from.isAfter(to)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "'from' must be on or before 'to'");
        }
    }

    private PriceResponse toPriceResponse(PriceObservation observation) {
        return new PriceResponse(
                observation.getSymbol(),
                observation.getPrice().toPlainString(),
                observation.getFetchedAt().truncatedTo(ChronoUnit.SECONDS).toString()
        );
    }
}
