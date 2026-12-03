package com.studyapp.backend.service;

public final class FlashcardGenerationException extends RuntimeException {
    public enum Reason {
        UNAVAILABLE, PROVIDER_FAILURE, TIMEOUT, QUOTA
    }

    private final Reason reason;
    private final long retryAfterSeconds;

    FlashcardGenerationException(Reason reason, String detail) {
        this(reason, detail, 0);
    }

    FlashcardGenerationException(Reason reason, String detail, long retryAfterSeconds) {
        super(detail);
        this.reason = reason;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public Reason reason() {
        return this.reason;
    }

    public long retryAfterSeconds() {
        return this.retryAfterSeconds;
    }
}
