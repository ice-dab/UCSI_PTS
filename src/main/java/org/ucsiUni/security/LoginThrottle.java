package org.ucsiUni.security;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * In-memory login throttling: 5 consecutive failures per email lock login for 60 seconds.
 * Time comes from an injectable Clock so tests can advance time deterministically.
 *
 * Note: in-memory only. Upgrade path when multi-instance: move counters/locks
 * to a shared store (database table or Redis) keyed by normalized email.
 */
public class LoginThrottle {

    public static final int MAX_FAILURES = 5;
    public static final Duration LOCK_DURATION = Duration.ofSeconds(60);

    private final Clock clock;
    private final Map<String, Integer> failures = new HashMap<>();
    private final Map<String, Instant> lockedUntil = new HashMap<>();

    public LoginThrottle() {
        this(Clock.systemUTC());
    }

    public LoginThrottle(Clock clock) {
        this.clock = Objects.requireNonNull(clock);
    }

    public synchronized void recordFailure(String email) {
        String key = normalize(email);
        if (isLockedKey(key)) {
            return;
        }
        int count = failures.getOrDefault(key, 0) + 1;
        if (count >= MAX_FAILURES) {
            lockedUntil.put(key, clock.instant().plus(LOCK_DURATION));
            failures.remove(key);
        } else {
            failures.put(key, count);
        }
    }

    public synchronized void recordSuccess(String email) {
        String key = normalize(email);
        failures.remove(key);
        lockedUntil.remove(key);
    }

    public synchronized boolean isLocked(String email) {
        return isLockedKey(normalize(email));
    }

    public synchronized long remainingSeconds(String email) {
        Instant until = lockedUntil.get(normalize(email));
        if (until == null) {
            return 0;
        }
        long seconds = Duration.between(clock.instant(), until).getSeconds();
        return Math.max(0, seconds);
    }

    private boolean isLockedKey(String key) {
        Instant until = lockedUntil.get(key);
        if (until == null) {
            return false;
        }
        if (clock.instant().isBefore(until)) {
            return true;
        }
        lockedUntil.remove(key);
        return false;
    }

    private static String normalize(String email) {
        return email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
    }
}
