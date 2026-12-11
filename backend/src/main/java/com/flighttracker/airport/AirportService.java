package com.flighttracker.airport;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

/** In-memory directory of airports loaded from {@code airports.csv}. */
@Service
public class AirportService {

    private final Map<String, Airport> byCode = new LinkedHashMap<>();

    public AirportService() {
        try (InputStream in = new ClassPathResource("airports.csv").getInputStream();
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line = reader.readLine(); // header
            while ((line = reader.readLine()) != null) {
                if (line.isBlank()) {
                    continue;
                }
                String[] p = line.split(",");
                Airport airport = new Airport(p[0].trim(), p[1].trim(), p[2].trim(), p[3].trim(),
                        Double.parseDouble(p[4]), Double.parseDouble(p[5]));
                byCode.put(airport.iata(), airport);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load airports.csv", e);
        }
    }

    public Optional<Airport> find(String iata) {
        return iata == null ? Optional.empty() : Optional.ofNullable(byCode.get(iata.trim().toUpperCase(Locale.ROOT)));
    }

    public List<Airport> all() {
        return new ArrayList<>(byCode.values());
    }

    /** Case- and diacritics-insensitive search by IATA code, city, airport name or country. */
    public List<Airport> search(String query, int limit) {
        String q = normalize(query);
        if (q.isEmpty()) {
            return byCode.values().stream().limit(limit).toList();
        }
        return byCode.values().stream()
                .filter(a -> score(a, q) > 0)
                .sorted(Comparator.comparingInt((Airport a) -> -score(a, q)).thenComparing(Airport::city))
                .limit(limit)
                .toList();
    }

    private static int score(Airport a, String q) {
        if (a.iata().equalsIgnoreCase(q)) {
            return 100;
        }
        String city = normalize(a.city());
        if (city.startsWith(q)) {
            return 80;
        }
        if (normalize(a.name()).contains(q)) {
            return 60;
        }
        if (city.contains(q)) {
            return 50;
        }
        if (normalize(a.country()).startsWith(q)) {
            return 30;
        }
        return 0;
    }

    private static String normalize(String s) {
        if (s == null) {
            return "";
        }
        String n = Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        return n.replace('ł', 'l').replace('Ł', 'L').toLowerCase(Locale.ROOT);
    }
}
