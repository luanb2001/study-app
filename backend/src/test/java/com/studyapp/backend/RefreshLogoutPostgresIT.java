package com.studyapp.backend;

import com.studyapp.backend.repository.AuthenticationRepository;
import com.studyapp.backend.service.AccountEmailSender;
import com.studyapp.backend.service.AuthenticationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionDefinition;

import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL}", "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD}"
})
class RefreshLogoutPostgresIT {
    @Autowired private AuthenticationRepository authenticationRepository;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockitoBean private AccountEmailSender accountEmailSender;

    @Test
    void delayedLogoutOfLegacyTokenRevokesItsCommittedSuccessorAndPreservesIndependentLogin() throws Exception {
        String id = UUID.randomUUID().toString();
        String email = id + "@example.test";
        String password = UUID.randomUUID().toString();
        this.authenticationRepository.insertUser(id, email, this.passwordEncoder.encode(password));
        this.authenticationRepository.markEmailVerified(id);
        var original = this.authenticationService.login(email, password);
        this.jdbcTemplate.update("UPDATE refresh_tokens SET session_id = NULL WHERE user_id = ?", id);
        var separate = this.authenticationService.login(email, password);

        try (var worker = Executors.newSingleThreadExecutor()) {
            var held = this.transactionManager.getTransaction(new DefaultTransactionDefinition());

            try {
                var renewed = this.authenticationService.refresh(original.refreshToken());
                // The original credential expires while the rotated credential is still valid.
                this.jdbcTemplate.update("""
                        UPDATE refresh_tokens SET expires_at = CURRENT_TIMESTAMP
                        WHERE user_id = ? AND session_id IS NULL
                        """, id);
                renewed = this.authenticationService.refresh(renewed.refreshToken());
                String successor = renewed.refreshToken();
                int pid = this.jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                var logout = worker.submit(() -> this.authenticationService.logout(original.refreshToken()));
                await().atMost(Duration.ofSeconds(10)).until(() -> this.jdbcTemplate.queryForObject("""
                        SELECT EXISTS (SELECT 1 FROM pg_locks WHERE NOT granted AND ? = ANY(pg_blocking_pids(pid)))
                        """, Boolean.class, pid));
                this.transactionManager.commit(held);
                logout.get(10, TimeUnit.SECONDS);
                this.authenticationService.logout(original.refreshToken());
                assertThatThrownBy(() -> this.authenticationService.refresh(successor))
                        .isInstanceOf(AuthenticationService.InvalidRefreshTokenException.class);
                assertThat(this.authenticationService.refresh(separate.refreshToken()).accountId()).isEqualTo(id);
            } finally {

                if (!held.isCompleted()) {
                    this.transactionManager.rollback(held);
                }

            }
        }
    }
}
