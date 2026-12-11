package com.flighttracker.price;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.flighttracker.config.AppProperties;

@RestController
@RequestMapping("/api")
public class PriceController {

    private final PriceService prices;
    private final AppProperties props;

    public PriceController(PriceService prices, AppProperties props) {
        this.prices = prices;
        this.props = props;
    }

    @GetMapping("/flights/search")
    public PriceService.SearchResult search(
            @RequestParam String origin,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return prices.search(origin, destination, date);
    }

    @GetMapping("/prices/history")
    public HistoryResponse history(
            @RequestParam String origin,
            @RequestParam String destination,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(defaultValue = "14") int days) {
        List<Point> points = prices.history(origin, destination, date, days).stream()
                .map(p -> new Point(p.getObservedAt(), p.getPrice()))
                .toList();
        return new HistoryResponse(props.currency(), prices.providerName(), points);
    }

    @GetMapping("/meta")
    public Meta meta() {
        return new Meta(prices.providerName(), props.currency());
    }

    public record Point(Instant observedAt, BigDecimal price) {
    }

    public record HistoryResponse(String currency, String provider, List<Point> points) {
    }

    public record Meta(String provider, String currency) {
    }
}
