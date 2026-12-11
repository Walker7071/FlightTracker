package com.flighttracker.provider;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Source of flight prices. The rest of the application only depends on this interface, so a data
 * source can be replaced without touching search, history, alerts or the monitor.
 */
public interface FlightPriceProvider {

    /** Short identifier stored with every price point, e.g. {@code simulated}. */
    String name();

    /** Current offers for a route and day, in any order. May be empty when nothing is known. */
    List<FlightOffer> search(String origin, String destination, LocalDate date);

    /**
     * Past offers used to give a new route a price history right away. Most providers cannot do
     * this and return an empty list.
     */
    default List<FlightOffer> backfill(String origin, String destination, LocalDate date, Instant from, Instant to) {
        return List.of();
    }
}
