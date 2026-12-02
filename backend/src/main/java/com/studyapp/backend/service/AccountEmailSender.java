package com.studyapp.backend.service;

public interface AccountEmailSender {
    default void checkSendingLimit() {}

    void sendVerificationCode(String email, String code);

    void sendPasswordResetCode(String email, String code);

    final class DeliveryException extends RuntimeException {}

    final class SendingLimitException extends RuntimeException {
        private final long retryAfterSeconds;

        SendingLimitException(long retryAfterSeconds) {
            this.retryAfterSeconds = retryAfterSeconds;
        }

        public long retryAfterSeconds() {
            return this.retryAfterSeconds;
        }
    }
}
