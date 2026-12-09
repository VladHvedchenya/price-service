package com.vhvedchenya.priceservice.service.price;

import com.vhvedchenya.priceservice.model.price.PriceObservation;
import com.vhvedchenya.priceservice.model.price.PriceTrend;
import com.vhvedchenya.priceservice.repository.price.PriceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PriceQueryServiceTest {

    private static final String SYMBOL = "BNBUSDT";
    private static final Instant FROM = Instant.parse("2026-09-01T12:00:00Z");
    private static final Instant TO = Instant.parse("2026-09-01T12:01:00Z");

    @Mock
    private PriceRepository repository;

    @ParameterizedTest
    @CsvSource({"10.1, 10.2, UPWARD", "10.2, 10.1, DOWNWARD", "10.20, 10.200, FLAT"})
    void comparesFirstAndLastPrices(String first, String last, PriceTrend.Direction direction) {
        when(repository.findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtAscIdAsc(SYMBOL, FROM, TO))
                .thenReturn(Optional.of(new PriceObservation(SYMBOL, new BigDecimal(first), FROM)));
        when(repository.findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtDescIdDesc(SYMBOL, FROM, TO))
                .thenReturn(Optional.of(new PriceObservation(SYMBOL, new BigDecimal(last), TO)));

        assertThat(new PriceQueryService(repository, SYMBOL).findTrend(FROM, TO))
                .contains(new PriceTrend(SYMBOL, direction));
    }

    @Test
    void stopsAfterFindingNoObservationInPeriod() {
        when(repository.findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtAscIdAsc(SYMBOL, FROM, TO))
                .thenReturn(Optional.empty());

        assertThat(new PriceQueryService(repository, SYMBOL).findTrend(FROM, TO)).isEmpty();
        verifyNoMoreInteractions(repository);
    }
}
