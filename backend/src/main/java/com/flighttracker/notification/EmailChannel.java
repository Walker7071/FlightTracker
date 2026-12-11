package com.flighttracker.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import com.flighttracker.auth.AppUser;
import com.flighttracker.config.AppProperties;

/** Sends an e-mail when {@code flighttracker.mail.enabled=true} and an SMTP server is configured. */
@Component
public class EmailChannel implements NotificationChannel {

    private static final Logger log = LoggerFactory.getLogger(EmailChannel.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final AppProperties.Mail config;

    public EmailChannel(ObjectProvider<JavaMailSender> mailSender, AppProperties props) {
        this.mailSender = mailSender;
        this.config = props.mail();
    }

    @Override
    public void deliver(Notification notification, AppUser user) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (!config.enabled() || sender == null) {
            return;
        }
        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(config.from());
            mail.setTo(user.getEmail());
            mail.setSubject("Price alert: " + notification.getOrigin() + " → " + notification.getDestination());
            StringBuilder text = new StringBuilder(notification.getMessage()).append("\n\n");
            if (notification.getDeepLink() != null) {
                text.append("Book: ").append(notification.getDeepLink()).append("\n");
            }
            text.append("Manage your alerts: ").append(config.appUrl()).append("\n");
            mail.setText(text.toString());
            sender.send(mail);
        } catch (RuntimeException e) {
            log.warn("Could not send e-mail to user {}: {}", user.getId(), e.getMessage());
        }
    }
}
