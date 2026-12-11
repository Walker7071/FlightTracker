package com.flighttracker.alert;

import java.time.LocalDate;
import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PriceAlertRepository extends JpaRepository<PriceAlert, Long> {

    List<PriceAlert> findByUserIdOrderByCreatedAtDesc(Long userId);

    long countByUserIdAndActiveTrue(Long userId);

    List<PriceAlert> findByOriginAndDestinationAndDepartureDateAndActiveTrue(
            String origin, String destination, LocalDate departureDate);

    @Query("select distinct new com.flighttracker.alert.RouteKey(a.origin, a.destination, a.departureDate) "
            + "from PriceAlert a where a.active = true and a.departureDate >= :today")
    List<RouteKey> findActiveRoutes(@Param("today") LocalDate today);

    @Modifying
    @Query("update PriceAlert a set a.active = false where a.active = true and a.departureDate < :today")
    int deactivateExpired(@Param("today") LocalDate today);
}
