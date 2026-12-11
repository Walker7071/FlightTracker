package com.flighttracker.price;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Published after a new price point has been stored. Used to push live updates to browsers. */
public record PriceUpdatedEvent(String origin, String destination, LocalDate departureDate, BigDecimal price,
                                String currency, Instant observedAt) {
}
