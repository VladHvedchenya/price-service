package com.vhvedchenya.priceservice.controller.price;

import com.vhvedchenya.priceservice.model.price.PriceObservation;
import com.vhvedchenya.priceservice.repository.price.PriceRepository;
import org.junit.jupiter.api.Test;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"binance.symbol=BNBUSDT", "binance.polling.enabled=false"})
@AutoConfigureMockMvc
@Testcontainers
@Transactional
class PriceControllerTest {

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
}
