package com.vhvedchenya.priceservice.client.binance;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BinanceClientTest {

    private static final String BASE_URL = "https://binance.example";
    private static final String SYMBOL = "BNBUSDT";
    private static final String PRICE_URL = BASE_URL + "/api/v3/avgPrice?symbol=" + SYMBOL;

    private MockRestServiceServer server;
    private BinanceClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new BinanceClient(builder, BASE_URL);
    }

    @Test
    void returnsAveragePriceForRequestedSymbol() {
        server.expect(requestTo(PRICE_URL))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess("""
                        {"mins":5,"price":"9.35751834","closeTime":1694061154503}
                        """, MediaType.APPLICATION_JSON));

        assertThat(client.fetchAveragePrice(SYMBOL)).isEqualByComparingTo("9.35751834");
        server.verify();
    }

    @Test
    void throwsWhenPriceIsMissing() {
        server.expect(requestTo(PRICE_URL))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        IllegalStateException error = assertThrows(
                IllegalStateException.class, () -> client.fetchAveragePrice(SYMBOL));

        assertThat(error).hasMessage("Binance response is missing the price");
        server.verify();
    }

    @Test
    void preservesRetryAfterWhenRateLimited() {
        server.expect(requestTo(PRICE_URL))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .header(HttpHeaders.RETRY_AFTER, "60"));

        HttpClientErrorException.TooManyRequests error = assertThrows(
                HttpClientErrorException.TooManyRequests.class,
                () -> client.fetchAveragePrice(SYMBOL));

        assertThat(error.getResponseHeaders()).isNotNull();
        assertThat(error.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER))
                .isEqualTo("60");
        server.verify();
    }
}
