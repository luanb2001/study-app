package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.repository.AuthenticationRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL:jdbc:h2:mem:studyapp-auth-test;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD:}"
})
@AutoConfigureMockMvc
class AuthenticationRateLimitTest {
    private static final String PASSWORD = "correct-horse-battery";
    private static final Duration WINDOW = Duration.ofMinutes(15);

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AtomicLong ticker;
    @Autowired private AuthenticationRepository authenticationRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @MockitoBean private AccountEmailSender accountEmailSender;

    @Test
    void normalizedLoginLimitFollowsTheAccountAcrossOriginsAndExpires() throws Exception {
        String existing = this.createAccount(true);
        String unknown = this.email();
        String origin = this.origin();

        for (int i = 0; i < 8; i++) {
            String candidate = i % 2 == 0 ? existing.toUpperCase(Locale.ROOT) : existing;
            var wrong = this.login(origin, candidate, "incorrect-password");
            assertThat(wrong.getStatus()).isEqualTo(401);
            this.assertSameResponse(wrong, this.login(origin, unknown, "incorrect-password"));
        }

        String anotherOrigin = this.origin();
        var blocked = this.login(anotherOrigin, existing, PASSWORD);
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isEqualTo("900");
        this.assertSameResponse(blocked, this.login(anotherOrigin, unknown, PASSWORD));

        String independent = this.createAccount(true);
        assertThat(this.login(origin, independent, PASSWORD).getStatus()).isEqualTo(200);

        this.ticker.addAndGet(WINDOW.minusMillis(500).toNanos());
        assertThat(this.login(origin, existing, PASSWORD).getHeader("Retry-After")).isEqualTo("1");
        this.ticker.addAndGet(Duration.ofMillis(500).toNanos());
        assertThat(this.login(origin, existing, PASSWORD).getStatus()).isEqualTo(200);
        assertThat(this.login(origin, unknown, PASSWORD).getStatus()).isEqualTo(401);
    }

    @Test
    void originLimitCoversDifferentAccountsAndIgnoresUntrustedForwardingHeaders() throws Exception {
        String origin = this.origin();

        for (int i = 0; i < 30; i++) {
            assertThat(this.send("/password/forgot", origin, Map.of("email", this.email())).getStatus())
                    .isEqualTo(200);
        }

        String existing = this.createAccount(true);
        var blocked = this.send("/password/forgot", origin, Map.of("email", existing));
        assertThat(blocked.getStatus()).isEqualTo(429);
        this.assertSameResponse(blocked, this.send("/password/forgot", origin, Map.of("email", this.email())));
        assertThat(this.login(origin, existing, PASSWORD).getStatus()).isEqualTo(200);
        assertThat(this.send("/password/forgot", this.origin(), Map.of("email", existing)).getStatus()).isEqualTo(200);
        this.ticker.addAndGet(WINDOW.toNanos());
        assertThat(this.send("/password/forgot", origin, Map.of("email", existing)).getStatus()).isEqualTo(200);
        verify(this.accountEmailSender, times(1)).sendPasswordResetCode(eq(existing), anyString());
    }

    @Test
    void concurrentRequestsShareOneAccountLimit() throws Exception {
        String email = this.email();
        var start = new CountDownLatch(1);

        try (var workers = Executors.newVirtualThreadPerTaskExecutor()) {
            var attempts = IntStream.range(0, 12).mapToObj(i -> workers.submit(() -> {
                assertThat(start.await(5, TimeUnit.SECONDS)).isTrue();
                return this.send("/password/forgot", this.origin(), Map.of("email", email)).getStatus();
            })).toList();
            start.countDown();

            int admitted = 0;

            for (var attempt : attempts) {
                int status = attempt.get(10, TimeUnit.SECONDS);
                assertThat(status).isIn(200, 429);
                admitted += status == 200 ? 1 : 0;
            }

            assertThat(admitted).isEqualTo(5);
        }
    }

    @Test
    void refreshLimitFollowsAccountAcrossRotationsAndLeavesCredentialUsableAfterWindow() throws Exception {
        String existing = this.createAccount(true);
        String firstOrigin = this.origin();
        String token = this.token(this.login(firstOrigin, existing, PASSWORD));

        for (int i = 0; i < 30; i++) {
            token = this.token(this.send("/refresh", firstOrigin, Map.of("refreshToken", token)));
        }

        String secondOrigin = this.origin();
        var blocked = this.send("/refresh", secondOrigin, Map.of("refreshToken", token));
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isEqualTo("900");
        assertThat(this.send("/refresh", secondOrigin, Map.of("refreshToken", UUID.randomUUID().toString()))
                .getStatus()).isEqualTo(401);
        this.ticker.addAndGet(WINDOW.toNanos());
        assertThat(this.send("/refresh", secondOrigin, Map.of("refreshToken", token)).getStatus()).isEqualTo(200);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void codeAttemptsCooldownAndExpirationSurviveRateLimits(boolean resetPassword) throws Exception {
        String existing = this.createAccount(resetPassword);
        String start = resetPassword ? "/password/forgot" : "/resend-verification";
        String finish = resetPassword ? "/password/reset" : "/verify-email";
        String origin = this.origin();

        this.assertSameResponse(this.send(start, origin, Map.of("email", existing)),
                this.send(start, origin, Map.of("email", this.email())));
        ArgumentCaptor<String> issued = ArgumentCaptor.forClass(String.class);

        if (resetPassword) {
            verify(this.accountEmailSender).sendPasswordResetCode(eq(existing), issued.capture());
        } else {
            verify(this.accountEmailSender).sendVerificationCode(eq(existing), issued.capture());
        }

        String code = issued.getValue();
        String wrong = code.equals("000000") ? "000001" : "000000";

        for (int i = 0; i < 5; i++) {
            var rejected = this.send(finish, origin, this.codePayload(existing, wrong, resetPassword));
            assertThat(rejected.getStatus()).isEqualTo(400);

            if (i == 0) {
                this.assertSameResponse(rejected,
                        this.send(finish, origin, this.codePayload(this.email(), wrong, resetPassword)));
            }

        }

        assertThat(this.send(finish, origin, this.codePayload(existing, code, resetPassword)).getStatus()).isEqualTo(400);
        assertThat(this.send(start, this.origin(), Map.of("email", existing)).getStatus()).isEqualTo(200);

        if (resetPassword) {
            verify(this.accountEmailSender, times(1)).sendPasswordResetCode(eq(existing), anyString());
        } else {
            verify(this.accountEmailSender, times(1)).sendVerificationCode(eq(existing), anyString());
        }

        this.jdbcTemplate.update("""
                UPDATE auth_action_tokens SET created_at = ?
                WHERE user_id = (SELECT id FROM app_users WHERE email = ?)
                """, Timestamp.from(Instant.now().minusSeconds(61)), existing);
        assertThat(this.send(start, origin, Map.of("email", existing)).getStatus()).isEqualTo(200);

        if (resetPassword) {
            verify(this.accountEmailSender, times(2)).sendPasswordResetCode(eq(existing), issued.capture());
        } else {
            verify(this.accountEmailSender, times(2)).sendVerificationCode(eq(existing), issued.capture());
        }

        this.jdbcTemplate.update("""
                UPDATE auth_action_tokens SET expires_at = CURRENT_TIMESTAMP
                WHERE user_id = (SELECT id FROM app_users WHERE email = ?)
                """, existing);
        assertThat(this.send(finish, origin, this.codePayload(existing, issued.getValue(), resetPassword)).getStatus())
                .isEqualTo(400);
    }

    @Test
    void emailDeliveryFailureLeavesResponsesNeutralAndRollsBackIssuance() throws Exception {
        String verified = this.createAccount(true);
        String unverified = this.createAccount(false);
        String newAddress = this.email();
        String origin = this.origin();
        doThrow(new AccountEmailSender.DeliveryException()).when(this.accountEmailSender)
                .sendPasswordResetCode(eq(verified), anyString());
        doThrow(new AccountEmailSender.DeliveryException()).when(this.accountEmailSender)
                .sendVerificationCode(anyString(), anyString());

        this.assertSameResponse(this.send("/password/forgot", origin, Map.of("email", verified)),
                this.send("/password/forgot", origin, Map.of("email", this.email())));
        this.assertSameResponse(this.send("/resend-verification", origin, Map.of("email", unverified)),
                this.send("/resend-verification", origin, Map.of("email", this.email())));
        var registration = this.send("/register", origin, Map.of("email", newAddress, "password", PASSWORD));
        assertThat(registration.getStatus()).isEqualTo(201);
        this.assertSameResponse(registration,
                this.send("/register", origin, Map.of("email", verified, "password", PASSWORD)));
        assertThat(this.authenticationRepository.userByEmailForUpdate(newAddress)).isEmpty();
        assertThat(this.jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM auth_action_tokens t JOIN app_users u ON u.id = t.user_id
                WHERE u.email IN (?, ?)
                """, Integer.class, verified, unverified)).isZero();
    }

    @Test
    void emailIsSentWithoutHoldingATransactionAndReplacesTheEarlierCode() throws Exception {
        String address = this.email();
        List<Boolean> transactionActive = new ArrayList<>();
        doAnswer(invocation -> transactionActive.add(TransactionSynchronizationManager.isActualTransactionActive()))
                .when(this.accountEmailSender).sendVerificationCode(eq(address), anyString());

        this.send("/register", this.origin(), Map.of("email", address, "password", PASSWORD));
        this.jdbcTemplate.update("""
                UPDATE auth_action_tokens SET created_at = ?
                WHERE user_id = (SELECT id FROM app_users WHERE email = ?)
                """, Timestamp.from(Instant.now().minusSeconds(120)), address);
        this.send("/resend-verification", this.origin(), Map.of("email", address));

        assertThat(transactionActive).containsExactly(false, false);
        assertThat(this.jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM auth_action_tokens t JOIN app_users u ON u.id = t.user_id WHERE u.email = ?
                """, Integer.class, address)).isEqualTo(1);
    }

    private Map<String, String> codePayload(String email, String code, boolean resetPassword) {
        return resetPassword ? Map.of("email", email, "code", code, "newPassword", PASSWORD)
                : Map.of("email", email, "code", code);
    }

    private MockHttpServletResponse login(String origin, String email, String password) throws Exception {
        return this.send("/login", origin, Map.of("email", email, "password", password));
    }

    private MockHttpServletResponse send(String path, String origin, Map<String, String> payload) throws Exception {
        return this.mockMvc.perform(post("/api/auth" + path)
                        .contentType(MediaType.APPLICATION_JSON)
                        .header("X-Forwarded-For", this.origin())
                        .header("Forwarded", "for=" + this.origin())
                        .content(this.objectMapper.writeValueAsBytes(payload))
                        .with(request -> {
                            request.setRemoteAddr(origin);
                            return request;
                        }))
                .andReturn().getResponse();
    }

    private void assertSameResponse(MockHttpServletResponse first, MockHttpServletResponse second) throws Exception {
        assertThat(second.getStatus()).isEqualTo(first.getStatus());
        assertThat(second.getContentAsString()).isEqualTo(first.getContentAsString());
        assertThat(second.getHeader("Retry-After")).isEqualTo(first.getHeader("Retry-After"));
    }

    private String token(MockHttpServletResponse response) throws Exception {
        assertThat(response.getStatus()).isEqualTo(200);
        return this.objectMapper.readTree(response.getContentAsString()).get("refreshToken").asText();
    }

    private String createAccount(boolean verified) {
        String email = this.email();
        String id = UUID.randomUUID().toString();
        this.authenticationRepository.insertUser(id, email, this.passwordEncoder.encode(PASSWORD));

        if (verified) {
            this.authenticationRepository.markEmailVerified(id);
        }

        return email;
    }

    private String email() {
        return UUID.randomUUID() + "@example.test";
    }

    private String origin() {
        String bits = UUID.randomUUID().toString().substring(0, 8);
        return "2001:db8:" + bits.substring(0, 4) + ":" + bits.substring(4) + "::1";
    }

    @TestConfiguration
    static class TestLimitConfiguration {
        @Bean
        AtomicLong ticker() {
            return new AtomicLong();
        }

        @Bean
        @Primary
        AuthenticationRateLimiter testRateLimiter(AtomicLong ticker) {
            return new AuthenticationRateLimiter(ticker::get);
        }
    }
}
