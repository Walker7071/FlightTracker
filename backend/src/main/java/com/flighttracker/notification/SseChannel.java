package com.flighttracker.notification;

import org.springframework.stereotype.Component;

import com.flighttracker.auth.AppUser;
import com.flighttracker.stream.SseHub;

/** Pushes the notification to the user's open browser tabs. */
@Component
public class SseChannel implements NotificationChannel {

    private final SseHub hub;

    public SseChannel(SseHub hub) {
        this.hub = hub;
    }

    @Override
    public void deliver(Notification notification, AppUser user) {
        hub.sendToUser(user.getId(), "notification", NotificationView.of(notification));
    }
}
