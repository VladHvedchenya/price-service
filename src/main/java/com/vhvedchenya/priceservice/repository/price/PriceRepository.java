package com.vhvedchenya.priceservice.repository.price;

import com.vhvedchenya.priceservice.model.price.PriceObservation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PriceRepository extends JpaRepository<PriceObservation, Long> {
    Optional<PriceObservation> findFirstBySymbolOrderByFetchedAtDescIdDesc(String symbol);
}
