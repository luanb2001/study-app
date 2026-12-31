package com.studyapp.backend.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;

@Service
public class AuthenticationRateLimiter {
    private static final long WINDOW_NANOS = Duration.ofMinutes(15).toNanos();
    private static final int MAX_ORIGINS = 4_096;
    private static final int MAX_ACCOUNTS = 16_384;

    private final LongSupplier ticker;
    private final Map<Action, Counters> counters = new EnumMap<>(Action.class);

    @Autowired
    public AuthenticationRateLimiter() {
        this(System::nanoTime);
    }

    AuthenticationRateLimiter(LongSupplier ticker) {
        this.ticker = ticker;

        for (Action action : Action.values()) {
            this.counters.put(action, new Counters());
        }

    }

    public synchronized void check(Action action, String origin, String email) {
        long now = this.ticker.getAsLong();
        Counters counters = this.counters.get(action);
        this.consume(counters.origins(), origin, action.originLimit, MAX_ORIGINS, now);

        if (email != null) {
            this.consume(counters.accounts(), AuthenticationService.normalizeEmail(email),
                    action.accountLimit, MAX_ACCOUNTS, now);
        }

    }

    synchronized void checkRefreshAccount(String email) {
        this.consume(this.counters.get(Action.REFRESH).accounts(), email,
                Action.REFRESH.accountLimit, MAX_ACCOUNTS, this.ticker.getAsLong());
    }

    private void consume(LinkedHashMap<String, Window> windows, String key,
                         int limit, int capacity, long now) {
        // All windows have the same duration and updates preserve their insertion order.
        while (!windows.isEmpty() && now - windows.firstEntry().getValue().deadline() >= 0) {
            windows.pollFirstEntry();
        }

        Window current = windows.get(key);

        if (current == null) {

            if (windows.size() >= capacity) {
                throw this.excess(windows.firstEntry().getValue().deadline() - now);
            }

            current = new Window(now + WINDOW_NANOS, 0);
        }

        if (current.used() >= limit) {
            throw this.excess(current.deadline() - now);
        }

        windows.put(key, new Window(current.deadline(), current.used() + 1));
    }

    private RateLimitExceededException excess(long remainingNanos) {
        return new RateLimitExceededException(1 + TimeUnit.NANOSECONDS.toSeconds(remainingNanos - 1));
    }

    public enum Action {
        REGISTER(3, 20),
        LOGIN(8, 60),
        DELETE_ACCOUNT(8, 60),
        DELETION_STATUS(0, 60),
        RESEND_VERIFICATION(5, 30),
        VERIFY_EMAIL(15, 60),
        FORGOT_PASSWORD(5, 30),
        RESET_PASSWORD(15, 60),
        REFRESH(30, 120),
        LOGOUT(0, 120);

        private final int accountLimit;
        private final int originLimit;

        Action(int accountLimit, int originLimit) {
            this.accountLimit = accountLimit;
            this.originLimit = originLimit;
        }
    }

    private record Window(long deadline, int used) {}

    private record Counters(LinkedHashMap<String, Window> origins, LinkedHashMap<String, Window> accounts) {
        Counters() {
            this(new LinkedHashMap<>(), new LinkedHashMap<>());
        }
    }

    public static final class RateLimitExceededException extends RuntimeException {
        private final long retryAfterSeconds;

        private RateLimitExceededException(long retryAfterSeconds) {
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public long retryAfterSeconds() {
            return this.retryAfterSeconds;
        }
    }
}
