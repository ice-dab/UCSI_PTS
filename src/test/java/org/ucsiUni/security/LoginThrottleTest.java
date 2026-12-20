package org.ucsiUni.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Deterministic throttle tests: time comes from a mutable test clock, never real waiting. */
class LoginThrottleTest {

    private static class MutableClock extends Clock {
        private Instant instant;

        MutableClock(Instant instant) {
            this.instant = instant;
        }

        void advance(Duration duration) {
            instant = instant.plus(duration);
        }

        @Override
        public ZoneOffset getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return instant;
        }
    }

    @Test
    void locksOnFifthConsecutiveFailure() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-08T00:00:00Z"));
        LoginThrottle throttle = new LoginThrottle(clock);
        String email = "user@pts.local";
        for (int i = 1; i <= 4; i++) {
            throttle.recordFailure(email);
            assertFalse(throttle.isLocked(email), "should not lock before 5 failures");
        }
        throttle.recordFailure(email);
        assertTrue(throttle.isLocked(email));
    }

    @Test
    void lockExpiresAfterSixtySeconds() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-08T00:00:00Z"));
        LoginThrottle throttle = new LoginThrottle(clock);
        String email = "user@pts.local";
        for (int i = 0; i < 5; i++) {
            throttle.recordFailure(email);
        }
        assertTrue(throttle.isLocked(email));
        clock.advance(Duration.ofSeconds(61));
        assertFalse(throttle.isLocked(email));
    }

    @Test
    void successClearsFailureCount() {
        MutableClock clock = new MutableClock(Instant.parse("2026-12-08T00:00:00Z"));
        LoginThrottle throttle = new LoginThrottle(clock);
        String email = "user@pts.local";
        for (int i = 0; i < 4; i++) {
            throttle.recordFailure(email);
        }
        throttle.recordSuccess(email);
        for (int i = 0; i < 4; i++) {
            throttle.recordFailure(email);
        }
        assertFalse(throttle.isLocked(email));
    }
}
