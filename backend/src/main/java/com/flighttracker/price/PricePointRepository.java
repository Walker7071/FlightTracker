package com.flighttracker.price;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PricePointRepository extends JpaRepository<PricePoint, Long> {

    List<PricePoint> findByOriginAndDestinationAndDepartureDateAndObservedAtAfterOrderByObservedAtAsc(
            String origin, String destination, LocalDate departureDate, Instant after);

    Optional<PricePoint> findFirstByOriginAndDestinationAndDepartureDateOrderByObservedAtDesc(
            String origin, String destination, LocalDate departureDate);

    boolean existsByOriginAndDestinationAndDepartureDate(String origin, String destination, LocalDate departureDate);
}
