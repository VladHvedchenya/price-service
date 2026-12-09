package com.vhvedchenya.priceservice.controller.price;

import com.vhvedchenya.priceservice.model.price.PriceObservation;
import com.vhvedchenya.priceservice.repository.price.PriceRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"binance.symbol=BNBUSDT", "binance.polling.enabled=false"})
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class PriceControllerTest {

    private static final String FROM = "2026-09-01T12:00:00Z";
    private static final String TO = "2026-09-01T12:01:00Z";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PriceRepository repository;

    @Test
    void returnsLatestSavedPriceAsJson() throws Exception {
        repository.save(new PriceObservation(
                "BNBUSDT", new BigDecimal("9.35751834"), Instant.parse("2026-09-01T12:00:01.123456Z")));
        repository.save(new PriceObservation(
                "BNBUSDT", new BigDecimal("9.10000000"), Instant.parse("2026-09-01T12:00:00Z")));

        mockMvc.perform(get("/api/v1/prices/latest"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {
                          "symbol": "BNBUSDT",
                          "price": "9.35751834",
                          "fetchedAt": "2026-09-01T12:00:01Z"
                        }
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void returnsNotFoundWhenThereIsNoPriceForConfiguredSymbol() throws Exception {
        repository.save(new PriceObservation(
                "BTCUSDT", new BigDecimal("1000"), Instant.parse("2026-09-01T12:00:00Z")));

        mockMvc.perform(get("/api/v1/prices/latest"))
                .andExpect(status().isNotFound());
    }

    @Test
    void returnsAveragePriceAsJsonNumber() throws Exception {
        Instant from = Instant.parse("2026-09-01T12:00:00Z");
        Instant to = Instant.parse("2026-09-01T12:01:00Z");
        repository.save(new PriceObservation("BNBUSDT", new BigDecimal("10.1"), from));
        repository.save(new PriceObservation("BNBUSDT", new BigDecimal("10.3"), to));

        mockMvc.perform(get("/api/v1/prices/average").param("from", from.toString()).param("to", to.toString()))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(content().json("""
                        {"averagePrice": 10.2}
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void returnsNotFoundWhenPeriodContainsNoPrices() throws Exception {
        repository.save(new PriceObservation(
                "BNBUSDT", new BigDecimal("10.1"), Instant.parse("2026-09-01T12:00:00Z")));

        mockMvc.perform(get("/api/v1/prices/average")
                        .param("from", "2026-09-01T12:01:00Z")
                        .param("to", "2026-09-01T12:02:00Z"))
                .andExpect(status().isNotFound());
    }

    @Test
    void acceptsPeriodWithEqualBounds() throws Exception {
        Instant timestamp = Instant.parse("2026-09-01T12:00:00Z");
        repository.save(new PriceObservation("BNBUSDT", new BigDecimal("10.1"), timestamp));

        mockMvc.perform(get("/api/v1/prices/average")
                        .param("from", timestamp.toString())
                        .param("to", timestamp.toString()))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"averagePrice": 10.1}
                        """, JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @CsvSource({
            "not-a-date, 2026-09-01T12:01:00Z",
            "2026-09-01T12:02:00Z, 2026-09-01T12:01:00Z"
    })
    void returnsBadRequestForInvalidPeriod(String from, String to) throws Exception {
        mockMvc.perform(get("/api/v1/prices/average").param("from", from).param("to", to))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsBadRequestWhenBoundIsMissing() throws Exception {
        mockMvc.perform(get("/api/v1/prices/average").param("from", "2026-09-01T12:00:00Z"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void paginatesHistoryWithStableNewestFirstOrder() throws Exception {
        saveObservation("BNBUSDT", "10.0", FROM);
        saveObservation("BNBUSDT", "10.1", TO);
        saveObservation("BNBUSDT", "10.2", TO);
        saveObservation("BTCUSDT", "200", TO);
        saveObservation("BNBUSDT", "300", "2026-09-01T12:02:00Z");

        mockMvc.perform(get("/api/v1/prices")
                        .param("from", FROM).param("to", TO).param("page", "0").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "items": [
                            {"symbol": "BNBUSDT", "price": "10.2", "fetchedAt": "2026-09-01T12:01:00Z"},
                            {"symbol": "BNBUSDT", "price": "10.1", "fetchedAt": "2026-09-01T12:01:00Z"}
                          ],
                          "page": 0, "size": 2, "totalElements": 3, "hasNext": true
                        }
                        """, JsonCompareMode.STRICT));

        mockMvc.perform(get("/api/v1/prices")
                        .param("from", FROM).param("to", TO).param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items.length()").value(1))
                .andExpect(jsonPath("$.items[0].price").value("10.0"))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.hasNext").value(false));
    }

    @Test
    void returnsEmptyHistoryWithDefaultPagination() throws Exception {
        mockMvc.perform(get("/api/v1/prices").param("from", FROM).param("to", TO))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {"items": [], "page": 0, "size": 20, "totalElements": 0, "hasNext": false}
                        """, JsonCompareMode.STRICT));
    }

    @ParameterizedTest
    @CsvSource({"-1, 20", "0, 0", "0, 101", "2147483647, 2"})
    void rejectsInvalidPagination(int page, int size) throws Exception {
        mockMvc.perform(get("/api/v1/prices")
                        .param("from", FROM).param("to", TO)
                        .param("page", Integer.toString(page)).param("size", Integer.toString(size)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void returnsTrendBetweenFirstAndLastObservations() throws Exception {
        saveObservation("BNBUSDT", "10.0", FROM);
        saveObservation("BNBUSDT", "20.0", "2026-09-01T12:00:30Z");
        saveObservation("BNBUSDT", "9.0", TO);
        saveObservation("BTCUSDT", "200", TO);

        mockMvc.perform(get("/api/v1/prices/trend").param("from", FROM).param("to", TO))
                .andExpect(status().isOk())
                .andExpect(content().json("""
                        {
                          "symbol": "BNBUSDT",
                          "start_date": "2026-09-01T12:00:00Z",
                          "end_date": "2026-09-01T12:01:00Z",
                          "trend": "DOWNWARD"
                        }
                        """, JsonCompareMode.STRICT));
    }

    @Test
    void returnsFlatTrendForOneObservation() throws Exception {
        saveObservation("BNBUSDT", "10.0", FROM);

        mockMvc.perform(get("/api/v1/prices/trend").param("from", FROM).param("to", TO))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trend").value("FLAT"));
    }

    @Test
    void returnsNotFoundWhenThereAreNoObservationsForTrend() throws Exception {
        mockMvc.perform(get("/api/v1/prices/trend").param("from", FROM).param("to", TO))
                .andExpect(status().isNotFound());
    }

    private void saveObservation(String symbol, String price, String timestamp) {
        repository.save(new PriceObservation(symbol, new BigDecimal(price), Instant.parse(timestamp)));
    }
}
