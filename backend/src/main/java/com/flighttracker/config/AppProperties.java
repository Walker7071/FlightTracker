package com.flighttracker.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Application settings, bound from the {@code flighttracker.*} properties. */
@ConfigurationProperties(prefix = "flighttracker")
public record AppProperties(
        @DefaultValue("simulated") String priceProvider,
        @DefaultValue("PLN") String currency,
        @DefaultValue("300") int cacheTtlSeconds,
        @DefaultValue Monitor monitor,
        @DefaultValue Jwt jwt,
        @DefaultValue Travelpayouts travelpayouts,
        @DefaultValue Mail mail) {

    public record Monitor(
            @DefaultValue("true") boolean enabled,
            @DefaultValue("900") int intervalSeconds,
            @DefaultValue("20") int initialDelaySeconds) {
    }

    public record Jwt(
            @DefaultValue("") String secret,
            @DefaultValue("24") int expirationHours) {
    }

    public record Travelpayouts(
            @DefaultValue("") String token,
            @DefaultValue("") String marker,
            @DefaultValue("https://api.travelpayouts.com") String baseUrl,
            @DefaultValue("https://www.aviasales.com") String bookingUrl) {
    }

    public record Mail(
            @DefaultValue("false") boolean enabled,
            @DefaultValue("flighttracker@localhost") String from,
            @DefaultValue("http://localhost:8080") String appUrl) {
    }
}
