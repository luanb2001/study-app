package com.studyapp.backend.service;

import com.studyapp.backend.service.AccountEmailSender.SendingLimitException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;

final class ResendEmailQuota {
    private static final int MAX_DAILY_ATTEMPTS = 10;
    private static final long DEFAULT_RETRY_SECONDS = 60;
    private static final long MAX_RETRY_SECONDS = Duration.ofDays(31).toSeconds();

    private final Clock clock;
    private Instant dailyReset = Instant.MIN;
    private Instant providerPausedUntil = Instant.MIN;
    private int dailyAttempts;

    ResendEmailQuota(Clock clock) {
        this.clock = clock;
    }

    synchronized void check() {
        this.check(this.clock.instant());
    }

    synchronized void reserve() {
        Instant now = this.clock.instant();
        this.check(now);

        if (!now.isBefore(this.dailyReset)) {
            this.dailyReset = nextUtcDay(now);
            this.dailyAttempts = 0;
        }

        this.dailyAttempts++;
    }

    private void check(Instant now) {
        Instant pausedUntil = this.providerPausedUntil;

        if (this.dailyAttempts >= MAX_DAILY_ATTEMPTS && this.dailyReset.isAfter(pausedUntil)) {
            pausedUntil = this.dailyReset;
        }

        if (now.isBefore(pausedUntil)) {
            Duration wait = Duration.between(now, pausedUntil);
            throw new SendingLimitException(wait.toSeconds() + (wait.getNano() == 0 ? 0 : 1));
        }

    }

    synchronized void pause(String errorCode, String retryAfter) {
        Instant now = this.clock.instant();
        long seconds = retrySeconds(retryAfter);

        Instant deadline = switch (errorCode) {
            case "daily_quota_exceeded" -> nextUtcDay(now);
            case "monthly_quota_exceeded" -> now.plusSeconds(seconds == 0 ? 86_400 : seconds);
            default -> now.plusSeconds(seconds == 0 ? DEFAULT_RETRY_SECONDS : seconds);
        };

        if (now.plusSeconds(seconds).isAfter(deadline)) {
            deadline = now.plusSeconds(seconds);
        }

        if (deadline.isAfter(this.providerPausedUntil)) {
            this.providerPausedUntil = deadline;
        }

    }

    private static long retrySeconds(String retryAfter) {
        try {
            return Math.clamp(Long.parseLong(retryAfter), 0, MAX_RETRY_SECONDS);
        } catch (NumberFormatException exception) {
            return 0;
        }
    }

    private static Instant nextUtcDay(Instant now) {
        return now.truncatedTo(ChronoUnit.DAYS).plus(1, ChronoUnit.DAYS);
    }
}
