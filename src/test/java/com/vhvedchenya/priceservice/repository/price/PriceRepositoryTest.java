package com.vhvedchenya.priceservice.repository.price;

import com.vhvedchenya.priceservice.model.price.PriceObservation;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.math.BigDecimal;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class PriceRepositoryTest {

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:17");

    @DynamicPropertySource
    static void configureDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Autowired
    private PriceRepository repository;

    @Autowired
    private TestEntityManager entityManager;

    @Test
    void savesAndReadsObservationFromPostgres() {
        BigDecimal price = new BigDecimal("9.35751834");
        Instant fetchedAt = Instant.parse("2026-09-01T12:34:56.123456Z");

        PriceObservation saved = repository.saveAndFlush(new PriceObservation("BNBUSDT", price, fetchedAt));
        assertThat(saved.getId()).isNotNull();
        entityManager.clear();

        PriceObservation reloaded = repository.findById(saved.getId()).orElseThrow();

        assertThat(reloaded.getSymbol()).isEqualTo("BNBUSDT");
        assertThat(reloaded.getPrice()).isEqualByComparingTo(price);
        assertThat(reloaded.getFetchedAt()).isEqualTo(fetchedAt);
    }

    @Test
    void findsLatestObservationForRequestedSymbol() {
        Instant latestFetchedAt = Instant.parse("2026-09-01T12:01:00Z");
        repository.save(new PriceObservation("BNBUSDT", new BigDecimal("101"), latestFetchedAt));
        PriceObservation expected = repository.save(
                new PriceObservation("BNBUSDT", new BigDecimal("102"), latestFetchedAt));
        repository.save(new PriceObservation("BNBUSDT", new BigDecimal("100"), latestFetchedAt.minusSeconds(60)));
        repository.save(new PriceObservation("BTCUSDT", new BigDecimal("200"), latestFetchedAt.plusSeconds(60)));

        assertThat(repository.findFirstBySymbolOrderByFetchedAtDescIdDesc("BNBUSDT"))
                .hasValueSatisfying(observation -> assertThat(observation.getId()).isEqualTo(expected.getId()));
    }

    @Test
    void returnsEmptyWhenRequestedSymbolHasNoObservations() {
        Instant fetchedAt = Instant.parse("2026-09-01T12:01:00Z");
        repository.save(new PriceObservation("BTCUSDT", new BigDecimal("200"), fetchedAt));

        assertThat(repository.findFirstBySymbolOrderByFetchedAtDescIdDesc("BNBUSDT")).isEmpty();
    }

    @Test
    void averagesOnlyObservationsOfRequestedSymbolWithinInclusivePeriod() {
        Instant from = Instant.parse("2026-09-01T12:00:00Z");
        Instant to = Instant.parse("2026-09-01T12:01:00Z");
        repository.save(new PriceObservation("BNBUSDT", new BigDecimal("10.000000000000000001"), from));
        repository.save(new PriceObservation("BNBUSDT", new BigDecimal("10.000000000000000003"), to));
        repository.save(new PriceObservation("BTCUSDT", new BigDecimal("200"), from));
        repository.save(new PriceObservation("BNBUSDT", new BigDecimal("100"), from.minusSeconds(1)));
        repository.save(new PriceObservation("BNBUSDT", new BigDecimal("300"), to.plusSeconds(1)));

        assertThat(repository.findAveragePrice("BNBUSDT", from, to))
                .hasValueSatisfying(average -> assertThat(average)
                        .isEqualByComparingTo("10.000000000000000002"));
    }
}
