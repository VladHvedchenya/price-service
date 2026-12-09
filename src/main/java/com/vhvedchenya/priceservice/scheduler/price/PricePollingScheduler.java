package com.vhvedchenya.priceservice.scheduler.price;

import com.vhvedchenya.priceservice.service.price.PriceCollectionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;

@Component
public class PricePollingScheduler {

    private static final Logger log = LoggerFactory.getLogger(PricePollingScheduler.class);
    private static final Duration RATE_LIMIT_FALLBACK = Duration.ofMinutes(1);
    private static final Duration IP_BAN_FALLBACK = Duration.ofDays(3);

    private final PriceCollectionService service;
    private final Clock clock;
    private Instant nextAllowedPoll = Instant.MIN;

    public PricePollingScheduler(PriceCollectionService service, Clock clock) {
        this.service = service;
        this.clock = clock;
    }

    public void poll() {
        if (clock.instant().isBefore(nextAllowedPoll)) {
            return;
        }

        try {
            service.collectPrice();
        } catch (RestClientResponseException failure) {
            handleHttpFailure(failure);
        } catch (RestClientException failure) {
            log.warn("Binance request failed. The next scheduled poll will try again", failure);
        }
    }

    private void handleHttpFailure(RestClientResponseException failure) {
        int status = failure.getStatusCode().value();
        if (status != HttpStatus.TOO_MANY_REQUESTS.value() && status != HttpStatus.I_AM_A_TEAPOT.value()) {
            log.warn("Binance returned HTTP {}. The next scheduled poll will try again", status);
            return;
        }

        HttpHeaders headers = failure.getResponseHeaders();
        String retryAfter = headers == null ? null : headers.getFirst(HttpHeaders.RETRY_AFTER);
        Instant now = clock.instant();
        Duration fallback = status == HttpStatus.I_AM_A_TEAPOT.value() ? IP_BAN_FALLBACK : RATE_LIMIT_FALLBACK;
        nextAllowedPoll = retryDeadline(now, retryAfter, fallback);
        log.warn("Binance returned HTTP {}. Polling paused until {}", status, nextAllowedPoll);
    }

    private Instant retryDeadline(Instant now, String retryAfter, Duration fallback) {
        if (retryAfter != null) {
            try {
                long seconds = Long.parseLong(retryAfter.trim());
                if (seconds >= 0) {
                    return now.plusSeconds(seconds);
                }
            } catch (NumberFormatException | DateTimeException | ArithmeticException ignored) {
                // Use the fallback for malformed or unrepresentable delays.
            }
        }

        log.warn("Binance Retry-After is missing or invalid. Using a fallback pause of {}", fallback);
        return now.plus(fallback);
    }
}
