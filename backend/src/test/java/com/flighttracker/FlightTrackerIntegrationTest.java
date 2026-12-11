package com.flighttracker;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import com.flighttracker.monitor.PriceMonitor;
import com.jayway.jsonpath.JsonPath;

@SpringBootTest(properties = {
        "flighttracker.monitor.enabled=true",
        "flighttracker.monitor.initial-delay-seconds=100000",
        "flighttracker.monitor.interval-seconds=100000"})
@AutoConfigureMockMvc
class FlightTrackerIntegrationTest {

    private static final String PASSWORD = "correct-horse";

    @Autowired
    MockMvc mvc;

    @Autowired
    PriceMonitor monitor;

    private final String date = LocalDate.now(ZoneOffset.UTC).plusDays(30).toString();

    private String register() throws Exception {
        String email = "user-" + UUID.randomUUID() + "@example.com";
        String body = mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(body, "$.token");
    }

    private static String bearer(String token) {
        return "Bearer " + token;
    }

    private String alertJson(String destination, int maxPrice) {
        return "{\"origin\":\"WAW\",\"destination\":\"%s\",\"departureDate\":\"%s\",\"maxPrice\":%d}"
                .formatted(destination, date, maxPrice);
    }

    @Test
    void searchIsPublicAndReturnsSortedOffersWithInsight() throws Exception {
        mvc.perform(get("/api/flights/search").param("origin", "WAW").param("destination", "BCN").param("date", date))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offers.length()").value(4))
                .andExpect(jsonPath("$.provider").value("simulated"))
                .andExpect(jsonPath("$.insight.level").exists());

        mvc.perform(get("/api/prices/history").param("origin", "WAW").param("destination", "BCN").param("date", date))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.points.length()").value(org.hamcrest.Matchers.greaterThan(10)));
    }

    @Test
    void searchValidatesInput() throws Exception {
        mvc.perform(get("/api/flights/search").param("origin", "WAW").param("destination", "WAW").param("date", date))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/flights/search").param("origin", "WAW").param("destination", "ZZZ").param("date", date))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/flights/search").param("origin", "WAW").param("destination", "BCN")
                        .param("date", "2020-01-01"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void airportAutocompleteWorks() throws Exception {
        mvc.perform(get("/api/airports").param("q", "krak"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].iata").value("KRK"));
    }

    @Test
    void protectedEndpointsNeedAValidToken() throws Exception {
        mvc.perform(get("/api/alerts")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/alerts").header("Authorization", "Bearer not-a-token"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/stream")).andExpect(status().isUnauthorized());
    }

    @Test
    void registrationAndLoginRules() throws Exception {
        String email = "dup-" + UUID.randomUUID() + "@example.com";
        String json = "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, PASSWORD);
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"x@example.com\",\"password\":\"short\"}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"%s\",\"password\":\"wrong-password\"}".formatted(email)))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").exists());
    }

    @Test
    void alertAboveCurrentPriceNotifiesImmediatelyAndOnlyOnce() throws Exception {
        String token = register();

        mvc.perform(post("/api/alerts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(alertJson("BCN", 99_999)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lastNotifiedPrice").exists())
                .andExpect(jsonPath("$.currentPrice").exists());

        mvc.perform(get("/api/notifications").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unread").value(1))
                .andExpect(jsonPath("$.items[0].origin").value("WAW"))
                .andExpect(jsonPath("$.items[0].destination").value("BCN"));

        // Another monitor pass must not create a duplicate for the same (or a higher) price.
        monitor.runOnce();
        String body = mvc.perform(get("/api/notifications").header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString();
        int count = JsonPath.<java.util.List<?>>read(body, "$.items").size();
        assertThat(count).isBetween(1, 2); // a second one only if the simulated price dipped further

        mvc.perform(post("/api/notifications/read-all").header("Authorization", bearer(token)))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/notifications").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.unread").value(0));
    }

    @Test
    void alertBelowCurrentPriceStaysQuiet() throws Exception {
        String token = register();
        mvc.perform(post("/api/alerts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(alertJson("LIS", 1)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lastNotifiedPrice").doesNotExist());
        monitor.runOnce();
        mvc.perform(get("/api/notifications").header("Authorization", bearer(token)))
                .andExpect(jsonPath("$.items.length()").value(0));
    }

    @Test
    void usersCannotSeeOrChangeEachOthersAlerts() throws Exception {
        String owner = register();
        String other = register();
        String created = mvc.perform(post("/api/alerts").header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content(alertJson("ATH", 1)))
                .andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        int id = JsonPath.read(created, "$.id");

        mvc.perform(get("/api/alerts").header("Authorization", bearer(other)))
                .andExpect(jsonPath("$.length()").value(0));
        mvc.perform(delete("/api/alerts/" + id).header("Authorization", bearer(other)))
                .andExpect(status().isNotFound());
        mvc.perform(patch("/api/alerts/" + id).header("Authorization", bearer(other))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false}"))
                .andExpect(status().isNotFound());

        mvc.perform(patch("/api/alerts/" + id).header("Authorization", bearer(owner))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"active\":false,\"maxPrice\":250}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false))
                .andExpect(jsonPath("$.maxPrice").value(250.0));
        mvc.perform(delete("/api/alerts/" + id).header("Authorization", bearer(owner)))
                .andExpect(status().isNoContent());
    }

    @Test
    void alertValidation() throws Exception {
        String token = register();
        mvc.perform(post("/api/alerts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(alertJson("WAW", 100)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/alerts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(alertJson("BCN", 0)))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/alerts").header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"origin\":\"WAW\",\"destination\":\"BCN\",\"departureDate\":\"2020-01-01\",\"maxPrice\":100}"))
                .andExpect(status().isBadRequest());
    }
}
