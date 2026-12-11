package com.flighttracker.monitor;

import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import com.flighttracker.alert.AlertService;
import com.flighttracker.alert.RouteKey;
import com.flighttracker.price.PriceService;
import com.flighttracker.provider.FlightOffer;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Background job: every few minutes it re-checks the price of each route that has an active alert, stores the
 * result in the price history and fires the alerts whose price limit has been reached.
 *
 * <p>Each route is requested once, however many users watch it, to stay within the provider's quota.
 */
@Component
@ConditionalOnProperty(name = "flighttracker.monitor.enabled", havingValue = "true", matchIfMissing = true)
public class PriceMonitor {

    private static final Logger log = LoggerFactory.getLogger(PriceMonitor.class);

    private final AlertService alerts;
    private final PriceService prices;
    private final Counter runs;
    private final Counter checks;
    private final Counter fired;
    private final AtomicBoolean running = new AtomicBoolean(false);

    public PriceMonitor(AlertService alerts, PriceService prices, MeterRegistry registry) {
        this.alerts = alerts;
        this.prices = prices;
        this.runs = registry.counter("flighttracker.monitor.runs");
        this.checks = registry.counter("flighttracker.monitor.route.checks");
        this.fired = registry.counter("flighttracker.alerts.fired");
    }

    @Scheduled(initialDelayString = "${flighttracker.monitor.initial-delay-seconds:20}",
            fixedDelayString = "${flighttracker.monitor.interval-seconds:900}",
            timeUnit = java.util.concurrent.TimeUnit.SECONDS)
    public void scheduledRun() {
        runOnce();
    }

    /** One full pass over all watched routes. Returns the number of alerts that fired. */
    public int runOnce() {
        if (!running.compareAndSet(false, true)) {
            return 0;
        }
        int total = 0;
        try {
            runs.increment();
            alerts.deactivateExpired();
            List<RouteKey> routes = alerts.activeRoutes();
            for (RouteKey route : routes) {
                total += check(route);
            }
            if (!routes.isEmpty()) {
                log.info("Price monitor checked {} route(s), {} alert(s) fired", routes.size(), total);
            }
        } finally {
            running.set(false);
        }
        return total;
    }

    private int check(RouteKey route) {
        try {
            checks.increment();
            List<FlightOffer> offers = prices.refresh(route.origin(), route.destination(), route.departureDate());
            int count = PriceService.cheapest(offers).map(o -> alerts.evaluate(route, o)).orElse(0);
            fired.increment(count);
            return count;
        } catch (RuntimeException e) {
            log.warn("Price check for {}-{} on {} failed: {}", route.origin(), route.destination(),
                    route.departureDate(), e.getMessage());
            return 0;
        }
    }
}
