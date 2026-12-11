package com.flighttracker.provider;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** One priced option for a route on a given day, as returned by a {@link FlightPriceProvider}. */
public record FlightOffer(
        String origin,
        String destination,
        LocalDate departureDate,
        BigDecimal price,
        String currency,
        String airline,
        int transfers,
        String deepLink,
        String provider,
        Instant observedAt) {
}
