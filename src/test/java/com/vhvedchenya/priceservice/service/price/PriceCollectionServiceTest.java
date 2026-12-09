package com.vhvedchenya.priceservice.service.price;

import com.vhvedchenya.priceservice.client.binance.BinanceClient;
import com.vhvedchenya.priceservice.model.price.PriceObservation;
import com.vhvedchenya.priceservice.repository.price.PriceRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.client.ResourceAccessException;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PriceCollectionServiceTest {

    private static final String SYMBOL = "BTCUSDT";
    private static final Instant FETCHED_AT = Instant.parse("2026-09-01T12:00:00Z");

    @Mock
    private BinanceClient binanceClient;

    @Mock
    private PriceRepository repository;

    private PriceCollectionService service;

    @BeforeEach
    void setUp() {
        Clock clock = Clock.fixed(FETCHED_AT, ZoneOffset.UTC);
        service = new PriceCollectionService(binanceClient, repository, clock, SYMBOL);
    }

    @Test
    void savesFetchedPriceWithConfiguredSymbolAndTime() {
        BigDecimal price = new BigDecimal("9.35751834");
        when(binanceClient.fetchAveragePrice(SYMBOL)).thenReturn(price);

        service.collectPrice();

        ArgumentCaptor<PriceObservation> observation = ArgumentCaptor.forClass(PriceObservation.class);
        verify(repository).save(observation.capture());
        assertThat(observation.getValue().getSymbol()).isEqualTo(SYMBOL);
        assertThat(observation.getValue().getPrice()).isEqualByComparingTo(price);
        assertThat(observation.getValue().getFetchedAt()).isEqualTo(FETCHED_AT);
    }

    @Test
    void propagatesBinanceFailureWithoutSavingAnObservation() {
        ResourceAccessException failure = new ResourceAccessException("Binance is unavailable");
        when(binanceClient.fetchAveragePrice(SYMBOL)).thenThrow(failure);

        assertThatThrownBy(service::collectPrice).isSameAs(failure);

        verifyNoInteractions(repository);
    }
}
