package com.flighttracker.alert;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** "Tell me when {origin} to {destination} on {departureDate} costs at most {maxPrice}." */
@Entity
@Table(name = "price_alert")
public class PriceAlert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 3)
    private String origin;

    @Column(nullable = false, length = 3)
    private String destination;

    @Column(name = "departure_date", nullable = false)
    private LocalDate departureDate;

    @Column(name = "max_price", nullable = false, precision = 10, scale = 2)
    private BigDecimal maxPrice;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false)
    private boolean active = true;

    @Column(name = "last_notified_price", precision = 10, scale = 2)
    private BigDecimal lastNotifiedPrice;

    @Column(name = "last_notified_at")
    private Instant lastNotifiedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected PriceAlert() {
    }

    public PriceAlert(Long userId, String origin, String destination, LocalDate departureDate, BigDecimal maxPrice,
                      String currency) {
        this.userId = userId;
        this.origin = origin;
        this.destination = destination;
        this.departureDate = departureDate;
        this.maxPrice = maxPrice;
        this.currency = currency;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public LocalDate getDepartureDate() { return departureDate; }
    public BigDecimal getMaxPrice() { return maxPrice; }
    public String getCurrency() { return currency; }
    public boolean isActive() { return active; }
    public BigDecimal getLastNotifiedPrice() { return lastNotifiedPrice; }
    public Instant getLastNotifiedAt() { return lastNotifiedAt; }
    public Instant getCreatedAt() { return createdAt; }

    public void setMaxPrice(BigDecimal maxPrice) {
        this.maxPrice = maxPrice;
        this.lastNotifiedPrice = null;
    }

    public void setActive(boolean active) {
        this.active = active;
        if (active) {
            this.lastNotifiedPrice = null;
        }
    }

    public void markNotified(BigDecimal price, Instant at) {
        this.lastNotifiedPrice = price;
        this.lastNotifiedAt = at;
    }

    public void resetNotified() {
        this.lastNotifiedPrice = null;
    }
}
