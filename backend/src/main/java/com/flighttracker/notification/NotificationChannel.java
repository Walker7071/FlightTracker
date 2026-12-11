package com.flighttracker.notification;

import com.flighttracker.auth.AppUser;

/** A way of delivering a notification to a user (live in the browser, e-mail, ...). */
public interface NotificationChannel {

    void deliver(Notification notification, AppUser user);
}
