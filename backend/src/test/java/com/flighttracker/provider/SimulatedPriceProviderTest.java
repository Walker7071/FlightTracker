package com.flighttracker.provider;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.flighttracker.airport.AirportService;

class SimulatedPriceProviderTest {

    private final SimulatedPriceProvider provider = new SimulatedPriceProvider(new AirportService(), "PLN");
    private final LocalDate date = LocalDate.now(ZoneOffset.UTC).plusDays(40);

    @Test
    void returnsPositivePricedOffersForKnownRoute() {
        List<FlightOffer> offers = provider.search("WAW", "BCN", date);
        assertThat(offers).hasSize(4);
        assertThat(offers).allSatisfy(o -> {
            assertThat(o.price()).isGreaterThan(BigDecimal.ZERO);
            assertThat(o.currency()).isEqualTo("PLN");
            assertThat(o.provider()).isEqualTo("simulated");
        });
    }

    @Test
    void isDeterministicWithinTheSameTimeStep() {
        Instant at = Instant.parse("2027-01-10T10:01:00Z");
        List<FlightOffer> a = provider.offersAt("WAW", "BCN", date, at);
        List<FlightOffer> b = provider.offersAt("WAW", "BCN", date, at.plusSeconds(120));
        assertThat(a).extracting(FlightOffer::price).containsExactlyElementsOf(b.stream().map(FlightOffer::price).toList());
    }

    @Test
    void longerRoutesCostMoreOnAverage() {
        Instant at = Instant.parse("2027-01-10T10:00:00Z");
        BigDecimal shortHaul = cheapest(provider.offersAt("WAW", "PRG", date, at));
        BigDecimal longHaul = cheapest(provider.offersAt("WAW", "JFK", date, at));
        assertThat(longHaul).isGreaterThan(shortHaul);
    }

    @Test
    void pricesChangeOverTime() {
        Instant start = Instant.parse("2027-01-10T00:00:00Z");
        long distinct = java.util.stream.IntStream.range(0, 48)
                .mapToObj(i -> cheapest(provider.offersAt("KRK", "LHR", date, start.plusSeconds(i * 900L))))
                .distinct().count();
        assertThat(distinct).isGreaterThan(5);
    }

    @Test
    void unknownOrIdenticalAirportsGiveNoOffers() {
        assertThat(provider.search("WAW", "ZZZ", date)).isEmpty();
        assertThat(provider.search("WAW", "WAW", date)).isEmpty();
    }

    @Test
    void backfillCoversTheRequestedPeriod() {
        Instant to = Instant.now();
        List<FlightOffer> history = provider.backfill("WAW", "BCN", date, to.minusSeconds(14 * 86_400L), to);
        assertThat(history).hasSize(14 * 4);
        assertThat(history).allSatisfy(o -> assertThat(o.observedAt()).isBefore(to));
    }

    private static BigDecimal cheapest(List<FlightOffer> offers) {
        return offers.stream().map(FlightOffer::price).min(BigDecimal::compareTo).orElseThrow();
    }
}
