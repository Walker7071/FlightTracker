package com.flighttracker.price;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PricePointRepository extends JpaRepository<PricePoint, Long> {

    List<PricePoint> findByOriginAndDestinationAndDepartureDateAndProviderAndObservedAtAfterOrderByObservedAtAsc(
            String origin, String destination, LocalDate departureDate, String provider, Instant after);

    Optional<PricePoint> findFirstByOriginAndDestinationAndDepartureDateAndProviderOrderByObservedAtDesc(
            String origin, String destination, LocalDate departureDate, String provider);

    boolean existsByOriginAndDestinationAndDepartureDateAndProvider(
            String origin, String destination, LocalDate departureDate, String provider);
}
