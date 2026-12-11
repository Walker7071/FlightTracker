package com.flighttracker.alert;

import java.math.BigDecimal;

/**
 * Decides whether a new price should trigger a notification. A user is told once when the price falls to
 * or below the limit, again only if it drops even lower, and the alert re-arms after the price rises above
 * the limit.
 */
public final class AlertEvaluator {

    public enum Decision {
        NONE, NOTIFY, REARM
    }

    private AlertEvaluator() {
    }

    public static Decision decide(BigDecimal maxPrice, BigDecimal lastNotifiedPrice, BigDecimal currentPrice) {
        if (currentPrice.compareTo(maxPrice) > 0) {
            return lastNotifiedPrice == null ? Decision.NONE : Decision.REARM;
        }
        if (lastNotifiedPrice == null || currentPrice.compareTo(lastNotifiedPrice) < 0) {
            return Decision.NOTIFY;
        }
        return Decision.NONE;
    }
}
