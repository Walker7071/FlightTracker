package com.flighttracker.notification;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.flighttracker.auth.AppUser;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService service;

    public NotificationController(NotificationService service) {
        this.service = service;
    }

    @GetMapping
    public Page list(@AuthenticationPrincipal AppUser user, @RequestParam(defaultValue = "30") int limit) {
        List<NotificationView> items = service.latest(user.getId(), limit).stream().map(NotificationView::of).toList();
        return new Page(service.unreadCount(user.getId()), items);
    }

    @PostMapping("/{id}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markRead(@AuthenticationPrincipal AppUser user, @PathVariable Long id) {
        service.markRead(user.getId(), id);
    }

    @PostMapping("/read-all")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void markAllRead(@AuthenticationPrincipal AppUser user) {
        service.markAllRead(user.getId());
    }

    public record Page(long unread, List<NotificationView> items) {
    }
}
