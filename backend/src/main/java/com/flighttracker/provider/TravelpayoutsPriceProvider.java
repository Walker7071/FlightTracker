package com.flighttracker.provider;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.flighttracker.config.AppProperties;

/**
 * Real prices from the Aviasales Data API (Travelpayouts). The API returns the cheapest tickets found by
 * Aviasales users in the last 48 hours, so the data is recent but cached rather than live airline inventory.
 * Using it requires a free Travelpayouts partner account and token, and its terms of use apply.
 */
public class TravelpayoutsPriceProvider implements FlightPriceProvider {

    public static final String NAME = "travelpayouts";
    private static final Logger log = LoggerFactory.getLogger(TravelpayoutsPriceProvider.class);

    private final RestClient client;
    private final AppProperties.Travelpayouts config;
    private final String currency;

    public TravelpayoutsPriceProvider(RestClient.Builder builder, AppProperties props) {
        this.config = props.travelpayouts();
        this.currency = props.currency();
        this.client = builder.baseUrl(config.baseUrl()).build();
    }

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public List<FlightOffer> search(String origin, String destination, LocalDate date) {
        if (config.token().isBlank()) {
            log.warn("TRAVELPAYOUTS_TOKEN is not set, returning no offers");
            return List.of();
        }
        try {
            Response response = client.get()
                    .uri(uri -> uri.path("/aviasales/v3/prices_for_dates")
                            .queryParam("origin", origin)
                            .queryParam("destination", destination)
                            .queryParam("departure_at", date.toString())
                            .queryParam("one_way", true)
                            .queryParam("currency", currency.toLowerCase())
                            .queryParam("sorting", "price")
                            .queryParam("limit", 10)
                            .build())
                    .header("X-Access-Token", config.token())
                    .retrieve()
                    .body(Response.class);
            if (response == null || response.data() == null) {
                return List.of();
            }
            Instant now = Instant.now();
            return response.data().stream()
                    .filter(item -> item.price() != null)
                    .map(item -> new FlightOffer(origin, destination, departureDate(item, date), item.price(),
                            currency, item.airline(), item.transfers() == null ? 0 : item.transfers(),
                            bookingLink(item.link()), NAME, now))
                    .toList();
        } catch (RestClientException e) {
            log.warn("Travelpayouts request failed for {}-{} on {}: {}", origin, destination, date, e.getMessage());
            return List.of();
        }
    }

    private static LocalDate departureDate(Item item, LocalDate fallback) {
        try {
            return item.departureAt() == null ? fallback : OffsetDateTime.parse(item.departureAt()).toLocalDate();
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    private String bookingLink(String link) {
        if (link == null || link.isBlank()) {
            return null;
        }
        String url = link.startsWith("http") ? link : config.bookingUrl() + link;
        if (!config.marker().isBlank()) {
            url += (url.contains("?") ? "&" : "?") + "marker=" + config.marker();
        }
        return url;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Response(List<Item> data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Item(
            BigDecimal price,
            String airline,
            Integer transfers,
            String link,
            @JsonProperty("departure_at") String departureAt) {
    }
}
