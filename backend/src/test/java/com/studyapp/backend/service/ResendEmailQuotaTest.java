package com.studyapp.backend.service;

import com.studyapp.backend.service.AccountEmailSender.SendingLimitException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.time.Clock;
import java.time.Instant;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ResendEmailQuotaTest {
    private final Clock clock = mock(Clock.class);
    private final ResendEmailQuota resendEmailQuota = new ResendEmailQuota(this.clock);

    @Test
    void admitsAtMostTenConcurrentAttemptsAndReopensAtUtcMidnight() throws Exception {
        when(this.clock.instant()).thenReturn(Instant.parse("2026-12-02T23:59:59.500Z"));
        var start = new CountDownLatch(1);

        try (var threads = Executors.newVirtualThreadPerTaskExecutor()) {
            var attempts = IntStream.range(0, 20).mapToObj(index -> threads.submit(() -> {
                assertThat(start.await(5, TimeUnit.SECONDS)).isTrue();

                try {
                    this.resendEmailQuota.reserve();
                    return true;
                } catch (SendingLimitException exception) {
                    assertThat(exception.retryAfterSeconds()).isEqualTo(1);
                    return false;
                }
            })).toList();
            start.countDown();

            int admitted = 0;

            for (var attempt : attempts) {
                admitted += attempt.get(5, TimeUnit.SECONDS) ? 1 : 0;
            }

            assertThat(admitted).isEqualTo(10);
        }

        this.assertPausedFor(1);
        when(this.clock.instant()).thenReturn(Instant.parse("2026-12-03T00:00:00Z"));
        this.resendEmailQuota.reserve();
        this.resendEmailQuota.check();
    }

    @ParameterizedTest
    @CsvSource({
            "daily_quota_exceeded, 1, 1800",
            "daily_quota_exceeded, 2000, 2000",
            "monthly_quota_exceeded, '', 86400",
            "monthly_quota_exceeded, 200000, 200000",
            "rate_limit_exceeded, 15, 15",
            "rate_limit_exceeded, invalid, 60"
    })
    void respectsProviderPauseWithoutShorteningIt(String error, String header, long seconds) {
        Instant now = Instant.parse("2026-12-02T23:30:00Z");
        when(this.clock.instant()).thenReturn(now);
        this.resendEmailQuota.pause(error, header);
        this.resendEmailQuota.pause("rate_limit_exceeded", "1");
        this.assertPausedFor(seconds);
        when(this.clock.instant()).thenReturn(now.plusSeconds(seconds));
        this.resendEmailQuota.reserve();
    }

    private void assertPausedFor(long seconds) {
        assertThatThrownBy(this.resendEmailQuota::check).isInstanceOfSatisfying(SendingLimitException.class,
                exception -> assertThat(exception.retryAfterSeconds()).isEqualTo(seconds));
    }
}
