package com.flighttracker.airport;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/airports")
public class AirportController {

    private final AirportService airports;

    public AirportController(AirportService airports) {
        this.airports = airports;
    }

    @GetMapping
    public List<Airport> search(@RequestParam(defaultValue = "") String q,
                                @RequestParam(defaultValue = "8") int limit) {
        return airports.search(q, Math.min(Math.max(limit, 1), 50));
    }
}
