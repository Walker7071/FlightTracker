package com.flighttracker.airport;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AirportServiceTest {

    private final AirportService service = new AirportService();

    @Test
    void findsByIataCodeIgnoringCase() {
        assertThat(service.find("krk")).get().extracting(Airport::city).isEqualTo("Kraków");
        assertThat(service.find("XXX")).isEmpty();
        assertThat(service.find(null)).isEmpty();
    }

    @Test
    void searchIgnoresDiacriticsAndPutsExactCodeFirst() {
        assertThat(service.search("krakow", 5)).extracting(Airport::iata).contains("KRK");
        assertThat(service.search("gdansk", 5)).extracting(Airport::iata).containsExactly("GDN");
        assertThat(service.search("WAW", 5).get(0).iata()).isEqualTo("WAW");
    }

    @Test
    void searchByCityReturnsAllItsAirports() {
        assertThat(service.search("london", 10)).extracting(Airport::iata).contains("LHR", "LGW", "STN", "LTN");
    }

    @Test
    void distanceIsPlausible() {
        Airport waw = service.find("WAW").orElseThrow();
        Airport bcn = service.find("BCN").orElseThrow();
        assertThat(waw.distanceKm(bcn)).isBetween(1_800.0, 1_950.0);
        assertThat(waw.distanceKm(waw)).isZero();
    }
}
