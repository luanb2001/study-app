package com.studyapp.backend.service;

import com.studyapp.backend.service.FlashcardGenerationException.Reason;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayDeque;
import java.util.Deque;

final class FlashcardGenerationQuota {
    static final int DAILY_LIMIT = 10;
    private final Clock clock;
    private final Deque<Attempt> attempts = new ArrayDeque<>();
    private Instant providerReset = Instant.MIN;

    FlashcardGenerationQuota(Clock clock) {
        this.clock = clock;
    }

    synchronized void reserve(String accountId) {
        Instant now = this.clock.instant();

        while (!this.attempts.isEmpty() && !this.attempts.getFirst().time().plus(Duration.ofDays(1)).isAfter(now)) {
            this.attempts.removeFirst();
        }

        this.checkWindow(now, this.providerReset, "Cota do Gemini Free esgotada.");

        if (this.attempts.size() >= DAILY_LIMIT) {
            this.checkWindow(now, this.attempts.getFirst().time().plus(Duration.ofDays(1)),
                    "Limite diário de gerações do servidor atingido.");
        }

        for (Attempt attempt : this.attempts) {

            if (attempt.accountId().equals(accountId)) {
                this.checkWindow(now, attempt.time().plusSeconds(60), "Aguarde antes de solicitar outra geração.");
            }

        }

        this.attempts.addLast(new Attempt(accountId, now));
    }

    /** Generations the server can still make today; none while Gemini reports its quota as exhausted. */
    synchronized int remaining() {
        Instant now = this.clock.instant();

        if (this.providerReset.isAfter(now)) {
            return 0;
        }

        long recent = this.attempts.stream().filter(attempt -> attempt.time().plus(Duration.ofDays(1)).isAfter(now)).count();
        return (int) Math.max(0, DAILY_LIMIT - recent);
    }

    synchronized FlashcardGenerationException providerExhausted(String retryAfter) {
        Instant now = this.clock.instant();
        Instant reset = this.providerResetTime(now, retryAfter);

        if (reset.isAfter(this.providerReset)) {
            this.providerReset = reset;
        }

        return this.limited(now, this.providerReset, "Cota do Gemini Free esgotada.");
    }

    private Instant providerResetTime(Instant now, String retryAfter) {
        try {
            return now.plusSeconds(Math.max(1, Integer.parseInt(retryAfter)));
        } catch (NumberFormatException ignored) {
            try {
                return ZonedDateTime.parse(retryAfter, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant();
            } catch (DateTimeParseException invalidDate) {
                return now.plusSeconds(60);
            }
        }
    }

    private void checkWindow(Instant now, Instant reset, String message) {

        if (reset.isAfter(now)) {
            throw this.limited(now, reset, message);
        }
    }

    private FlashcardGenerationException limited(Instant now, Instant reset, String message) {
        long seconds = Math.ceilDiv(Duration.between(now, reset).toMillis(), 1_000);
        return new FlashcardGenerationException(Reason.QUOTA, message, Math.max(1, seconds));
    }

    private record Attempt(String accountId, Instant time) {}
}
