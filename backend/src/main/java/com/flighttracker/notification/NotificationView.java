package com.flighttracker.notification;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

public record NotificationView(Long id, String message, BigDecimal price, String currency, String origin,
                               String destination, LocalDate departureDate, String deepLink, Instant createdAt,
                               boolean read) {

    public static NotificationView of(Notification n) {
        return new NotificationView(n.getId(), n.getMessage(), n.getPrice(), n.getCurrency(), n.getOrigin(),
                n.getDestination(), n.getDepartureDate(), n.getDeepLink(), n.getCreatedAt(), n.getReadAt() != null);
    }
}
