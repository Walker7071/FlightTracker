package com.flighttracker.provider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.flighttracker.config.AppProperties;

class TravelpayoutsPriceProviderTest {

    private static final String JSON = """
            {"success": true, "currency": "pln", "data": [
              {"origin": "KRK", "destination": "BCN", "price": 289, "airline": "FR", "transfers": 0,
               "departure_at": "2027-03-01T06:35:00+01:00", "link": "/search/KRK0103BCN1?t=abc", "unknown": 1},
              {"origin": "KRK", "destination": "BCN", "price": 412, "airline": "VY", "transfers": 1,
               "departure_at": "2027-03-01T14:10:00+01:00", "link": "/search/KRK0103BCN1?t=def"}
            ]}""";

    private MockRestServiceServer server;

    private TravelpayoutsPriceProvider provider(String token, String marker) {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        AppProperties props = new AppProperties("travelpayouts", "PLN", 300, new AppProperties.Monitor(true, 900, 20),
                new AppProperties.Jwt("", 24),
                new AppProperties.Travelpayouts(token, marker, "https://api.travelpayouts.com", "https://www.aviasales.com"),
                new AppProperties.Mail(false, "a@b.c", "http://localhost"));
        return new TravelpayoutsPriceProvider(builder, props);
    }

    @Test
    void mapsResponseAndAddsAffiliateMarkerToBookingLinks() {
        TravelpayoutsPriceProvider provider = provider("secret-token", "12345");
        server.expect(requestTo(startsWith("https://api.travelpayouts.com/aviasales/v3/prices_for_dates")))
                .andExpect(header("X-Access-Token", "secret-token"))
                .andExpect(queryParam("origin", "KRK"))
                .andExpect(queryParam("destination", "BCN"))
                .andExpect(queryParam("departure_at", "2027-03-01"))
                .andRespond(withSuccess(JSON, MediaType.APPLICATION_JSON));

        List<FlightOffer> offers = provider.search("KRK", "BCN", LocalDate.parse("2027-03-01"));

        assertThat(offers).hasSize(2);
        FlightOffer first = offers.get(0);
        assertThat(first.price()).isEqualByComparingTo(new BigDecimal("289"));
        assertThat(first.airline()).isEqualTo("FR");
        assertThat(first.transfers()).isZero();
        assertThat(first.departureDate()).isEqualTo(LocalDate.parse("2027-03-01"));
        assertThat(first.deepLink()).isEqualTo("https://www.aviasales.com/search/KRK0103BCN1?t=abc&marker=12345");
        assertThat(first.provider()).isEqualTo("travelpayouts");
        assertThat(offers.get(1).transfers()).isEqualTo(1);
        server.verify();
    }

    @Test
    void returnsNothingWhenTheApiFails() {
        TravelpayoutsPriceProvider provider = provider("secret-token", "");
        server.expect(requestTo(startsWith("https://api.travelpayouts.com/"))).andRespond(withServerError());
        assertThat(provider.search("KRK", "BCN", LocalDate.parse("2027-03-01"))).isEmpty();
    }

    @Test
    void doesNotCallTheApiWithoutAToken() {
        TravelpayoutsPriceProvider provider = provider("", "");
        assertThat(provider.search("KRK", "BCN", LocalDate.parse("2027-03-01"))).isEmpty();
        server.verify(); // no request was expected, none was made
    }
}
