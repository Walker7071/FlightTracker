package com.flighttracker.notification;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "notification")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "alert_id")
    private Long alertId;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(precision = 10, scale = 2)
    private BigDecimal price;

    @Column(length = 3)
    private String currency;

    @Column(length = 3)
    private String origin;

    @Column(length = 3)
    private String destination;

    @Column(name = "departure_date")
    private LocalDate departureDate;

    @Column(name = "deep_link", length = 1024)
    private String deepLink;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "read_at")
    private Instant readAt;

    protected Notification() {
    }

    public Notification(Long userId, Long alertId, String message, BigDecimal price, String currency, String origin,
                        String destination, LocalDate departureDate, String deepLink) {
        this.userId = userId;
        this.alertId = alertId;
        this.message = message;
        this.price = price;
        this.currency = currency;
        this.origin = origin;
        this.destination = destination;
        this.departureDate = departureDate;
        this.deepLink = deepLink;
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public Long getAlertId() { return alertId; }
    public String getMessage() { return message; }
    public BigDecimal getPrice() { return price; }
    public String getCurrency() { return currency; }
    public String getOrigin() { return origin; }
    public String getDestination() { return destination; }
    public LocalDate getDepartureDate() { return departureDate; }
    public String getDeepLink() { return deepLink; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReadAt() { return readAt; }

    public void markRead() {
        if (readAt == null) {
            readAt = Instant.now();
        }
    }
}
