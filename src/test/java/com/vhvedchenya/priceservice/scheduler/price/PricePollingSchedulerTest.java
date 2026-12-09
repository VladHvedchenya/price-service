package com.vhvedchenya.priceservice.scheduler.price;

import com.vhvedchenya.priceservice.service.price.PriceCollectionService;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.web.client.HttpClientErrorException;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;

import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PricePollingSchedulerTest {

    private static final Instant STARTED_AT = Instant.parse("2026-09-01T12:00:00Z");

    private final PriceCollectionService service = mock(PriceCollectionService.class);
    private final Clock clock = mock(Clock.class);
    private final PricePollingScheduler scheduler = new PricePollingScheduler(service, clock);

    @ParameterizedTest
    @ValueSource(ints = {429, 418})
    void waitsForRetryAfterBeforePollingAgain(int status) {
        verifyPollResumesAfter(status, "60", 60);
    }

    @ParameterizedTest
    @CsvSource({"429,,60", "418,invalid,259200"})
    void usesFallbackForMissingOrInvalidRetryAfter(int status, String retryAfter, long expectedSeconds) {
        verifyPollResumesAfter(status, retryAfter, expectedSeconds);
    }

    private void verifyPollResumesAfter(int status, String retryAfter, long expectedSeconds) {
        HttpHeaders headers = new HttpHeaders();
        if (retryAfter != null) {
            headers.set(HttpHeaders.RETRY_AFTER, retryAfter);
        }
        HttpClientErrorException response = HttpClientErrorException.create(
                HttpStatusCode.valueOf(status), "Rate limited", headers, new byte[0], StandardCharsets.UTF_8);
        doThrow(response).doNothing().when(service).collectPrice();
        when(clock.instant()).thenReturn(STARTED_AT);

        scheduler.poll();
        when(clock.instant()).thenReturn(STARTED_AT.plusSeconds(expectedSeconds - 1));
        scheduler.poll();
        verify(service).collectPrice();

        when(clock.instant()).thenReturn(STARTED_AT.plusSeconds(expectedSeconds));
        scheduler.poll();
        verify(service, times(2)).collectPrice();
    }
}
