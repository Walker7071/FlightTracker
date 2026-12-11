package com.flighttracker.price;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.flighttracker.airport.AirportService;
import com.flighttracker.config.AppProperties;
import com.flighttracker.provider.FlightOffer;
import com.flighttracker.provider.FlightPriceProvider;

/** Searches prices through the active provider, caches results and keeps the price history. */
@Service
public class PriceService {

    private static final Duration DUPLICATE_WINDOW = Duration.ofMinutes(10);
    private static final int MAX_DAYS_AHEAD = 360;

    private record CacheEntry(List<FlightOffer> offers, Instant fetchedAt) {
    }

    private final FlightPriceProvider provider;
    private final PricePointRepository points;
    private final AirportService airports;
    private final ApplicationEventPublisher events;
    private final Duration cacheTtl;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public PriceService(FlightPriceProvider provider, PricePointRepository points, AirportService airports,
                        ApplicationEventPublisher events, AppProperties props) {
        this.provider = provider;
        this.points = points;
        this.airports = airports;
        this.events = events;
        this.cacheTtl = Duration.ofSeconds(props.cacheTtlSeconds());
    }

    public String providerName() {
        return provider.name();
    }

    /** Offers for a route and day, served from a short-lived cache to save provider quota. */
    @Transactional
    public SearchResult search(String origin, String destination, LocalDate date) {
        Route route = validate(origin, destination, date);
        String key = route.key();
        CacheEntry cached = cache.get(key);
        if (cached != null && Instant.now().isBefore(cached.fetchedAt().plus(cacheTtl))) {
            return result(route, cached.offers(), cached.fetchedAt());
        }
        return result(route, fetchAndRecord(route), Instant.now());
    }

    /** Always asks the provider (used by the background monitor) and records the cheapest offer. */
    @Transactional
    public List<FlightOffer> refresh(String origin, String destination, LocalDate date) {
        return fetchAndRecord(validate(origin, destination, date));
    }

    @Transactional(readOnly = true)
    public List<PricePoint> history(String origin, String destination, LocalDate date, int days) {
        Route route = validate(origin, destination, date);
        Instant since = Instant.now().minus(Duration.ofDays(Math.min(Math.max(days, 1), 90)));
        return points.findByOriginAndDestinationAndDepartureDateAndProviderAndObservedAtAfterOrderByObservedAtAsc(
                route.origin(), route.destination(), route.date(), provider.name(), since);
    }

    public static Optional<FlightOffer> cheapest(List<FlightOffer> offers) {
        return offers.stream().min(Comparator.comparing(FlightOffer::price));
    }

    private List<FlightOffer> fetchAndRecord(Route route) {
        seedHistoryIfNew(route);
        List<FlightOffer> offers = provider.search(route.origin(), route.destination(), route.date()).stream()
                .sorted(Comparator.comparing(FlightOffer::price))
                .toList();
        Instant now = Instant.now();
        cache.put(route.key(), new CacheEntry(offers, now));
        cheapest(offers).ifPresent(this::record);
        return offers;
    }

    private void seedHistoryIfNew(Route route) {
        if (points.existsByOriginAndDestinationAndDepartureDateAndProvider(route.origin(), route.destination(),
                route.date(), provider.name())) {
            return;
        }
        Instant now = Instant.now();
        List<PricePoint> seeded = provider.backfill(route.origin(), route.destination(), route.date(),
                        now.minus(Duration.ofDays(14)), now.minus(Duration.ofHours(1)))
                .stream()
                .map(o -> toPoint(o))
                .toList();
        points.saveAll(seeded);
    }

    private void record(FlightOffer offer) {
        Optional<PricePoint> last = points.findFirstByOriginAndDestinationAndDepartureDateAndProviderOrderByObservedAtDesc(
                offer.origin(), offer.destination(), offer.departureDate(), offer.provider());
        boolean duplicate = last.isPresent()
                && last.get().getPrice().compareTo(offer.price()) == 0
                && last.get().getProvider().equals(offer.provider())
                && last.get().getObservedAt().isAfter(Instant.now().minus(DUPLICATE_WINDOW));
        if (!duplicate) {
            points.save(toPoint(offer));
            events.publishEvent(new PriceUpdatedEvent(offer.origin(), offer.destination(), offer.departureDate(),
                    offer.price(), offer.currency(), offer.observedAt()));
        }
    }

    private static PricePoint toPoint(FlightOffer o) {
        return new PricePoint(o.origin(), o.destination(), o.departureDate(), o.price(), o.currency(), o.provider(),
                o.airline(), o.deepLink(), o.observedAt());
    }

    private SearchResult result(Route route, List<FlightOffer> offers, Instant fetchedAt) {
        Insight insight = offers.isEmpty() ? null : insight(route, offers.get(0).price());
        return new SearchResult(route.origin(), route.destination(), route.date(), provider.name(), offers, insight,
                fetchedAt);
    }

    /** Compares the current best price with the median of the last 30 days. */
    private Insight insight(Route route, BigDecimal current) {
        List<BigDecimal> prices = points
                .findByOriginAndDestinationAndDepartureDateAndProviderAndObservedAtAfterOrderByObservedAtAsc(
                        route.origin(), route.destination(), route.date(), provider.name(),
                        Instant.now().minus(Duration.ofDays(30)))
                .stream().map(PricePoint::getPrice).sorted().toList();
        if (prices.size() < 6) {
            return null;
        }
        BigDecimal median = prices.get(prices.size() / 2);
        BigDecimal min = prices.get(0);
        double diff = current.subtract(median).doubleValue() / median.doubleValue() * 100;
        String level = diff <= -8 ? "LOW" : diff >= 8 ? "HIGH" : "TYPICAL";
        return new Insight(level, BigDecimal.valueOf(diff).setScale(0, RoundingMode.HALF_UP).intValue(), median, min);
    }

    private Route validate(String origin, String destination, LocalDate date) {
        String o = origin == null ? "" : origin.trim().toUpperCase(Locale.ROOT);
        String d = destination == null ? "" : destination.trim().toUpperCase(Locale.ROOT);
        if (airports.find(o).isEmpty()) {
            throw new IllegalArgumentException("Unknown origin airport: " + origin);
        }
        if (airports.find(d).isEmpty()) {
            throw new IllegalArgumentException("Unknown destination airport: " + destination);
        }
        if (o.equals(d)) {
            throw new IllegalArgumentException("Origin and destination must be different");
        }
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        if (date == null || date.isBefore(today)) {
            throw new IllegalArgumentException("Departure date must be today or later");
        }
        if (date.isAfter(today.plusDays(MAX_DAYS_AHEAD))) {
            throw new IllegalArgumentException("Departure date is too far in the future");
        }
        return new Route(o, d, date);
    }

    private record Route(String origin, String destination, LocalDate date) {
        String key() {
            return origin + "-" + destination + "-" + date;
        }
    }

    public record SearchResult(String origin, String destination, LocalDate date, String provider,
                               List<FlightOffer> offers, Insight insight, Instant fetchedAt) {
    }

    public record Insight(String level, int percentVsMedian, BigDecimal median30d, BigDecimal min30d) {
    }
}
