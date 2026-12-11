package com.flighttracker.notification;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flighttracker.alert.PriceAlert;
import com.flighttracker.auth.AppUser;
import com.flighttracker.auth.UserRepository;
import com.flighttracker.common.NotFoundException;
import com.flighttracker.provider.FlightOffer;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final List<NotificationChannel> channels;

    public NotificationService(NotificationRepository notifications, UserRepository users,
                               List<NotificationChannel> channels) {
        this.notifications = notifications;
        this.users = users;
        this.channels = channels;
    }

    /** Stores a notification for the alert owner and delivers it through every channel. */
    @Transactional
    public Notification priceDropped(PriceAlert alert, FlightOffer offer) {
        String message = "%s → %s on %s: %s %s (your limit: %s %s)".formatted(alert.getOrigin(),
                alert.getDestination(), alert.getDepartureDate(), format(offer.price()), offer.currency(),
                format(alert.getMaxPrice()), alert.getCurrency());
        Notification notification = notifications.save(new Notification(alert.getUserId(), alert.getId(), message,
                offer.price(), offer.currency(), alert.getOrigin(), alert.getDestination(), alert.getDepartureDate(),
                offer.deepLink()));
        alert.markNotified(offer.price(), Instant.now());

        users.findById(alert.getUserId()).ifPresent(user -> deliver(notification, user));
        return notification;
    }

    private void deliver(Notification notification, AppUser user) {
        for (NotificationChannel channel : channels) {
            try {
                channel.deliver(notification, user);
            } catch (RuntimeException e) {
                log.warn("Channel {} failed for user {}: {}", channel.getClass().getSimpleName(), user.getId(),
                        e.getMessage());
            }
        }
    }

    @Transactional(readOnly = true)
    public List<Notification> latest(Long userId, int limit) {
        return notifications.findByUserIdOrderByCreatedAtDesc(userId, PageRequest.of(0, Math.min(limit, 100)));
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notifications.countByUserIdAndReadAtIsNull(userId);
    }

    @Transactional
    public void markRead(Long userId, Long id) {
        Notification n = notifications.findById(id)
                .filter(x -> x.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Notification not found"));
        n.markRead();
    }

    @Transactional
    public void markAllRead(Long userId) {
        notifications.markAllRead(userId, Instant.now());
    }

    private static String format(BigDecimal value) {
        return value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString();
    }
}
