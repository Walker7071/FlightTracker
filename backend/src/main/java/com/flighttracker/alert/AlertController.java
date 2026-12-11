package com.flighttracker.alert;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.flighttracker.auth.AppUser;
import com.flighttracker.price.PricePoint;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

@RestController
@RequestMapping("/api/alerts")
public class AlertController {

    private final AlertService service;

    public AlertController(AlertService service) {
        this.service = service;
    }

    @GetMapping
    public List<AlertView> list(@AuthenticationPrincipal AppUser user) {
        return service.list(user.getId()).stream().map(this::view).toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AlertView create(@AuthenticationPrincipal AppUser user, @Valid @RequestBody CreateAlert body) {
        return view(service.create(user.getId(), body.origin(), body.destination(), body.departureDate(),
                body.maxPrice()));
    }

    @PatchMapping("/{id}")
    public AlertView update(@AuthenticationPrincipal AppUser user, @PathVariable Long id,
                            @Valid @RequestBody UpdateAlert body) {
        return view(service.update(user.getId(), id, body.maxPrice(), body.active()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal AppUser user, @PathVariable Long id) {
        service.delete(user.getId(), id);
    }

    private AlertView view(PriceAlert a) {
        PricePoint latest = service.latestPrice(a).orElse(null);
        return new AlertView(a.getId(), a.getOrigin(), a.getDestination(), a.getDepartureDate(), a.getMaxPrice(),
                a.getCurrency(), a.isActive(), a.getLastNotifiedPrice(), a.getLastNotifiedAt(), a.getCreatedAt(),
                latest == null ? null : latest.getPrice(), latest == null ? null : latest.getObservedAt());
    }

    public record CreateAlert(
            @NotBlank(message = "Origin is required") @Size(min = 3, max = 3, message = "Use a 3-letter IATA code") String origin,
            @NotBlank(message = "Destination is required") @Size(min = 3, max = 3, message = "Use a 3-letter IATA code") String destination,
            @NotNull(message = "Departure date is required") @FutureOrPresent(message = "Departure date must be today or later") LocalDate departureDate,
            @NotNull(message = "Price limit is required")
            @DecimalMin(value = "1", message = "Price limit must be at least 1")
            @DecimalMax(value = "100000", message = "Price limit is too high") BigDecimal maxPrice) {
    }

    public record UpdateAlert(
            @DecimalMin(value = "1", message = "Price limit must be at least 1")
            @DecimalMax(value = "100000", message = "Price limit is too high") BigDecimal maxPrice,
            Boolean active) {
    }

    public record AlertView(Long id, String origin, String destination, LocalDate departureDate, BigDecimal maxPrice,
                            String currency, boolean active, BigDecimal lastNotifiedPrice, Instant lastNotifiedAt,
                            Instant createdAt, BigDecimal currentPrice, Instant currentPriceAt) {
    }
}
