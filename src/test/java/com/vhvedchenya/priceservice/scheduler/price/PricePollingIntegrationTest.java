package com.vhvedchenya.priceservice.scheduler.price;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.vhvedchenya.priceservice.repository.price.PriceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {"BINANCE_POLL_INTERVAL=PT0.2S", "binance.symbol=BNBUSDT", "binance.polling.enabled=true"})
@AutoConfigureMockMvc
@Testcontainers
@DirtiesContext
@Import(PricePollingIntegrationTest.StubConfiguration.class)
class PricePollingIntegrationTest {

    private static final AtomicBoolean FIRST_RESPONSE = new AtomicBoolean(true);
    private static final AtomicBoolean ALLOW_RECOVERY = new AtomicBoolean();
    private static final CountDownLatch FAILURE_SENT = new CountDownLatch(1);
    private static final HttpServer BINANCE = startBinanceStub();

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void configureDependencies(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("binance.base-url", () -> "http://127.0.0.1:" + BINANCE.getAddress().getPort());
    }

    @Autowired
    private PriceRepository repository;

    @Autowired
    private MockMvc mockMvc;

    @TestConfiguration(proxyBeanMethods = false)
    static class StubConfiguration {

        @Bean(destroyMethod = "close")
        AutoCloseable binanceStubLifecycle() {
            return () -> BINANCE.stop(0);
        }
    }

    @Test
    void scheduledPollingKeepsSavedPriceDuringFailureAndRecovers() throws Exception {
        assertThat(FAILURE_SENT.await(10, SECONDS)).isTrue();
        assertThat(repository.count()).isEqualTo(1);
        assertLatestPrice("9.35751834");

        ALLOW_RECOVERY.set(true);

        await().atMost(Duration.ofSeconds(10)).untilAsserted(() -> {
            assertThat(repository.count()).isEqualTo(2);
            assertLatestPrice("9.50000000");
        });
    }

    private void assertLatestPrice(String price) throws Exception {
        mockMvc.perform(get("/api/v1/prices/latest"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.symbol").value("BNBUSDT"))
                .andExpect(jsonPath("$.price").value(price));
    }

    private static HttpServer startBinanceStub() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            server.createContext("/api/v3/avgPrice", PricePollingIntegrationTest::respondToPoll);
            server.start();
            return server;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    private static void respondToPoll(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (FIRST_RESPONSE.getAndSet(false)) {
                writePrice(exchange, "9.35751834");
            } else if (ALLOW_RECOVERY.getAndSet(false)) {
                writePrice(exchange, "9.50000000");
            } else {
                exchange.sendResponseHeaders(503, -1);
                FAILURE_SENT.countDown();
            }
        }
    }

    private static void writePrice(HttpExchange exchange, String price) throws IOException {
        byte[] response = ("{\"price\":\"" + price + "\"}").getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, response.length);
        exchange.getResponseBody().write(response);
    }
}
