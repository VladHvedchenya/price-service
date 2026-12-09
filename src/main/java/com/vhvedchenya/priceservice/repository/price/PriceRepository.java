package com.vhvedchenya.priceservice.repository.price;

import com.vhvedchenya.priceservice.model.price.PriceObservation;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;

public interface PriceRepository extends JpaRepository<PriceObservation, Long> {
    Optional<PriceObservation> findFirstBySymbolOrderByFetchedAtDescIdDesc(String symbol);

    @Query(value = """
            SELECT AVG(price)
            FROM price_observations
            WHERE symbol = :symbol
              AND fetched_at BETWEEN :from AND :to
            """, nativeQuery = true)
    Optional<BigDecimal> findAveragePrice(
            @Param("symbol") String symbol,
            @Param("from") Instant from,
            @Param("to") Instant to
    );

    Page<PriceObservation> findBySymbolAndFetchedAtBetween(String symbol, Instant from, Instant to, Pageable pageable);

    Optional<PriceObservation> findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtAscIdAsc(
            String symbol, Instant from, Instant to
    );

    Optional<PriceObservation> findFirstBySymbolAndFetchedAtBetweenOrderByFetchedAtDescIdDesc(
            String symbol, Instant from, Instant to
    );
}
