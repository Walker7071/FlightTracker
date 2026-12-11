package com.flighttracker.provider;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import com.flighttracker.airport.Airport;
import com.flighttracker.airport.AirportService;

/**
 * Demo data source. Prices are a deterministic function of the route, the departure date and the
 * current time (in 15-minute steps), so they move over time like real fares: they grow with distance,
 * rise when departure gets close, and wander up and down with occasional dips.
 *
 * <p>These are not real prices and the offers use made-up airline names.
 */
public class SimulatedPriceProvider implements FlightPriceProvider {

    public static final String NAME = "simulated";

    private static final long STEP_SECONDS = 15 * 60L;
    private static final String[] CARRIERS = {"Demo Air", "Sample Airways", "Mock Jet", "Test Wings"};

    private final AirportService airports;
    private final String currency;

    public SimulatedPriceProvider(AirportService airports, String currency) {
        this.airports = airports;
        this.currency = currency;
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<FlightOffer> search(String origin, String destination, LocalDate date) {
        return offersAt(origin, destination, date, Instant.now());
    }

    @Override
    public List<FlightOffer> backfill(String origin, String destination, LocalDate date, Instant from, Instant to) {
        List<FlightOffer> points = new ArrayList<>();
        for (Instant t = from; t.isBefore(to); t = t.plus(Duration.ofHours(6))) {
            offersAt(origin, destination, date, t).stream()
                    .min((a, b) -> a.price().compareTo(b.price()))
                    .ifPresent(points::add);
        }
        return points;
    }

    List<FlightOffer> offersAt(String origin, String destination, LocalDate date, Instant at) {
        Airport from = airports.find(origin).orElse(null);
        Airport to = airports.find(destination).orElse(null);
        if (from == null || to == null || origin.equalsIgnoreCase(destination)) {
            return List.of();
        }
        double km = from.distanceKm(to);
        long step = Math.floorDiv(at.getEpochSecond(), STEP_SECONDS);
        long routeSeed = hash(origin + "-" + destination);
        long daySeed = hash(origin + destination + date);

        double base = 55 + 0.105 * km;
        double daysAhead = Math.max(0, ChronoUnit.DAYS.between(at.atZone(ZoneOffset.UTC).toLocalDate(), date));
        double earlyBirdFactor = 1 + 0.9 * Math.exp(-daysAhead / 18.0);
        double weekdayFactor = switch (date.getDayOfWeek()) {
            case FRIDAY, SUNDAY -> 1.14;
            case SATURDAY -> 1.05;
            case TUESDAY, WEDNESDAY -> 0.9;
            default -> 1.0;
        };
        double routeFactor = 0.85 + 0.35 * unit(routeSeed);
        double dayFactor = 0.92 + 0.2 * unit(daySeed);

        // Two slow waves plus a little noise give believable curves; a rare deep dip makes alerts worth setting.
        double slowWave = 0.06 * Math.sin(step / 70.0 + unit(daySeed) * 6.28);
        double fastWave = 0.025 * Math.sin(step / 17.0 + unit(routeSeed) * 6.28);
        double noise = 0.012 * (unit(hash("n" + daySeed + ":" + step)) - 0.5) * 2;
        double dip = unit(hash("d" + daySeed + ":" + step / 40)) > 0.93 ? -0.16 : 0;
        double market = 1 + slowWave + fastWave + noise + dip;

        double cheapest = base * earlyBirdFactor * weekdayFactor * routeFactor * dayFactor * market;

        List<FlightOffer> offers = new ArrayList<>();
        for (int i = 0; i < CARRIERS.length; i++) {
            double variant = 1 + i * 0.09 + 0.05 * unit(hash(CARRIERS[i] + daySeed));
            int transfers = i == 3 ? 1 : 0;
            double price = cheapest * variant * (transfers == 1 ? 0.88 : 1.0);
            offers.add(new FlightOffer(origin.toUpperCase(), destination.toUpperCase(), date,
                    BigDecimal.valueOf(price).setScale(0, RoundingMode.HALF_UP).setScale(2),
                    currency, CARRIERS[i], transfers, null, NAME, at));
        }
        return offers;
    }

    private static long hash(String s) {
        long h = 1125899906842597L;
        for (int i = 0; i < s.length(); i++) {
            h = 31 * h + s.charAt(i);
        }
        h ^= (h >>> 33);
        h *= 0xff51afd7ed558ccdL;
        h ^= (h >>> 33);
        return h;
    }

    /** Maps a hash to a stable value in [0, 1). */
    private static double unit(long hash) {
        return ((hash & 0xFFFFFFFFL) % 1_000_000) / 1_000_000.0;
    }
}
