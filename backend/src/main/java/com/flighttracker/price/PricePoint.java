package com.flighttracker.price;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** The cheapest price seen for a route and departure day at a given moment. */
@Entity
@Table(name = "price_point")
public class PricePoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 3)
    private String origin;

    @Column(nullable = false, length = 3)
    private String destination;

    @Column(name = "departure_date", nullable = false)
    private LocalDate departureDate;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal price;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 32)
    private String provider;

    @Column(length = 64)
    private String airline;

    @Column(name = "deep_link", length = 1024)
    private String deepLink;

    @Column(name = "observed_at", nullable = false)
    private Instant observedAt;

    protected PricePoint() {
    }

    public PricePoint(String origin, String destination, LocalDate departureDate, BigDecimal price, String currency,
                      String provider, String airline, String deepLink, Instant observedAt) {
        this.origin = origin;
        this.destination = destination;
        this.departureDate = departureDate;
        this.price = price;
        this.currency = currency;
        this.provider = provider;
        this.airline = airline;
        this.deepLink = deepLink;
        this.observedAt = observedAt;
    }

    public Long getId() { return id; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public LocalDate getDepartureDate() { return departureDate; }
    public BigDecimal getPrice() { return price; }
    public String getCurrency() { return currency; }
    public String getProvider() { return provider; }
    public String getAirline() { return airline; }
    public String getDeepLink() { return deepLink; }
    public Instant getObservedAt() { return observedAt; }
}
