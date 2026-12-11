package com.flighttracker.alert;

import java.time.LocalDate;

/** A route on a given day, shared by all alerts that watch it so the provider is asked only once. */
public record RouteKey(String origin, String destination, LocalDate departureDate) {
}
