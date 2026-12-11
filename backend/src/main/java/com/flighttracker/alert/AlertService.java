package com.flighttracker.alert;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flighttracker.airport.AirportService;
import com.flighttracker.common.ConflictException;
import com.flighttracker.common.NotFoundException;
import com.flighttracker.config.AppProperties;
import com.flighttracker.notification.NotificationService;
import com.flighttracker.price.PricePoint;
import com.flighttracker.price.PricePointRepository;
import com.flighttracker.price.PriceService;
import com.flighttracker.provider.FlightOffer;

@Service
public class AlertService {

    static final int MAX_ACTIVE_ALERTS = 20;
    private static final Logger log = LoggerFactory.getLogger(AlertService.class);

    private final PriceAlertRepository alerts;
    private final PricePointRepository points;
    private final PriceService prices;
    private final NotificationService notifications;
    private final AirportService airports;
    private final AppProperties props;

    public AlertService(PriceAlertRepository alerts, PricePointRepository points, PriceService prices,
                        NotificationService notifications, AirportService airports, AppProperties props) {
        this.alerts = alerts;
        this.points = points;
        this.prices = prices;
        this.notifications = notifications;
        this.airports = airports;
        this.props = props;
    }

    @Transactional
    public PriceAlert create(Long userId, String origin, String destination, LocalDate date, BigDecimal maxPrice) {
        String o = origin.trim().toUpperCase(Locale.ROOT);
        String d = destination.trim().toUpperCase(Locale.ROOT);
        if (airports.find(o).isEmpty() || airports.find(d).isEmpty()) {
            throw new IllegalArgumentException("Unknown airport");
        }
        if (o.equals(d)) {
            throw new IllegalArgumentException("Origin and destination must be different");
        }
        if (date.isBefore(LocalDate.now(ZoneOffset.UTC))) {
            throw new IllegalArgumentException("Departure date must be today or later");
        }
        if (alerts.countByUserIdAndActiveTrue(userId) >= MAX_ACTIVE_ALERTS) {
            throw new ConflictException("You can have at most " + MAX_ACTIVE_ALERTS + " active alerts");
        }
        PriceAlert alert = alerts.save(new PriceAlert(userId, o, d, date,
                maxPrice.setScale(2, RoundingMode.HALF_UP), props.currency()));
        checkNow(alert);
        return alert;
    }

    @Transactional(readOnly = true)
    public List<PriceAlert> list(Long userId) {
        return alerts.findByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public PriceAlert update(Long userId, Long id, BigDecimal maxPrice, Boolean active) {
        PriceAlert alert = owned(userId, id);
        if (maxPrice != null) {
            alert.setMaxPrice(maxPrice.setScale(2, RoundingMode.HALF_UP));
        }
        if (active != null) {
            if (active && !alert.isActive() && alerts.countByUserIdAndActiveTrue(userId) >= MAX_ACTIVE_ALERTS) {
                throw new ConflictException("You can have at most " + MAX_ACTIVE_ALERTS + " active alerts");
            }
            alert.setActive(active);
        }
        if (alert.isActive()) {
            checkNow(alert);
        }
        return alert;
    }

    @Transactional
    public void delete(Long userId, Long id) {
        alerts.delete(owned(userId, id));
    }

    /** Last known best price for a route, used to show the current state next to an alert. */
    @Transactional(readOnly = true)
    public Optional<PricePoint> latestPrice(PriceAlert alert) {
        return points.findFirstByOriginAndDestinationAndDepartureDateAndProviderOrderByObservedAtDesc(
                alert.getOrigin(), alert.getDestination(), alert.getDepartureDate(), prices.providerName());
    }

    /** Applies a freshly observed best offer to every active alert on that route. Returns how many fired. */
    @Transactional
    public int evaluate(RouteKey route, FlightOffer cheapest) {
        int fired = 0;
        for (PriceAlert alert : alerts.findByOriginAndDestinationAndDepartureDateAndActiveTrue(
                route.origin(), route.destination(), route.departureDate())) {
            switch (AlertEvaluator.decide(alert.getMaxPrice(), alert.getLastNotifiedPrice(), cheapest.price())) {
                case NOTIFY -> {
                    notifications.priceDropped(alert, cheapest);
                    fired++;
                }
                case REARM -> alert.resetNotified();
                case NONE -> { }
            }
        }
        return fired;
    }

    @Transactional
    public int deactivateExpired() {
        return alerts.deactivateExpired(LocalDate.now(ZoneOffset.UTC));
    }

    @Transactional(readOnly = true)
    public List<RouteKey> activeRoutes() {
        return alerts.findActiveRoutes(LocalDate.now(ZoneOffset.UTC));
    }

    private void checkNow(PriceAlert alert) {
        try {
            PriceService.SearchResult result = prices.search(alert.getOrigin(), alert.getDestination(),
                    alert.getDepartureDate());
            if (!result.offers().isEmpty()) {
                evaluate(new RouteKey(alert.getOrigin(), alert.getDestination(), alert.getDepartureDate()),
                        result.offers().get(0));
            }
        } catch (RuntimeException e) {
            log.warn("Immediate check of alert {} failed: {}", alert.getId(), e.getMessage());
        }
    }

    private PriceAlert owned(Long userId, Long id) {
        return alerts.findById(id)
                .filter(a -> a.getUserId().equals(userId))
                .orElseThrow(() -> new NotFoundException("Alert not found"));
    }

    static Instant now() {
        return Instant.now();
    }
}
