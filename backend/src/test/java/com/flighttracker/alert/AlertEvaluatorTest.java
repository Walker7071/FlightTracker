package com.flighttracker.alert;

import static com.flighttracker.alert.AlertEvaluator.Decision.NONE;
import static com.flighttracker.alert.AlertEvaluator.Decision.NOTIFY;
import static com.flighttracker.alert.AlertEvaluator.Decision.REARM;
import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;

import org.junit.jupiter.api.Test;

class AlertEvaluatorTest {

    private static BigDecimal bd(String v) {
        return new BigDecimal(v);
    }

    @Test
    void doesNothingWhilePriceIsAboveLimit() {
        assertThat(AlertEvaluator.decide(bd("300"), null, bd("350"))).isEqualTo(NONE);
    }

    @Test
    void notifiesWhenPriceReachesLimit() {
        assertThat(AlertEvaluator.decide(bd("300"), null, bd("300"))).isEqualTo(NOTIFY);
        assertThat(AlertEvaluator.decide(bd("300"), null, bd("250"))).isEqualTo(NOTIFY);
    }

    @Test
    void doesNotRepeatForTheSamePriceOrAHigherOne() {
        assertThat(AlertEvaluator.decide(bd("300"), bd("250"), bd("250"))).isEqualTo(NONE);
        assertThat(AlertEvaluator.decide(bd("300"), bd("250"), bd("280"))).isEqualTo(NONE);
    }

    @Test
    void notifiesAgainWhenPriceDropsEvenLower() {
        assertThat(AlertEvaluator.decide(bd("300"), bd("250"), bd("220"))).isEqualTo(NOTIFY);
    }

    @Test
    void rearmsAfterPriceRisesAboveLimit() {
        assertThat(AlertEvaluator.decide(bd("300"), bd("250"), bd("320"))).isEqualTo(REARM);
        assertThat(AlertEvaluator.decide(bd("300"), null, bd("320"))).isEqualTo(NONE);
    }
}
