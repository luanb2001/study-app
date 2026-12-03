package com.studyapp.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.ReviewScheduleResponse;
import com.studyapp.backend.api.ApiModels.ScheduledStudyRequest;
import com.studyapp.backend.api.ApiModels.StudyRequest;
import com.studyapp.backend.service.AccountEmailSender;
import com.studyapp.backend.service.AuthenticationService;
import com.studyapp.backend.service.AuthenticationService.AuthenticationResponse;
import com.studyapp.backend.service.SyncService.SyncChange;
import com.studyapp.backend.service.SyncService.SyncEntityType;
import com.studyapp.backend.service.SyncService.SyncOperation;
import com.studyapp.backend.service.SyncService.SyncRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.postgresql.util.PSQLException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionDefinition;

import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL}", "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD}", "logging.level.org.springframework.web=INFO"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class AccountDeletionPostgresIT {
    private static final List<String> OWNED_TABLES = List.of("study_entries", "scheduled_studies",
            "review_schedules", "sync_change_log", "applied_sync_changes", "sync_entity_versions",
            "refresh_tokens", "auth_action_tokens", "flashcards");

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private AuthenticationService authenticationService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockitoBean private AccountEmailSender accountEmailSender;

    @Test
    void deletesOnlyAuthenticatedOwnerAndRejectsOldCredentialsAndQueueEvenAfterNewRegistration() throws Exception {
        var a = this.createAccount();
        var b = this.createAccount();
        var beforeA = this.snapshot(a.session().accountId());
        var beforeB = this.snapshot(b.session().accountId());
        this.mockMvc.perform(delete("/api/account")).andExpect(status().isUnauthorized());
        this.deleteAccount(a, b.password()).andExpect(status().isUnauthorized());
        assertThat(this.snapshot(a.session().accountId())).isEqualTo(beforeA);

        this.deleteAccount(a, a.password()).andExpect(status().isNoContent());
        this.assertGone(a.session().accountId());
        this.sync(a.session(), a.queue()).andExpect(status().isUnauthorized());
        this.mockMvc.perform(get("/api/studies").header("Authorization", "Bearer " + a.session().accessToken()))
                .andExpect(status().isUnauthorized());
        this.postJson("/api/auth/login", Map.of("email", a.session().email(), "password", a.password()))
                .andExpect(status().isUnauthorized());

        for (String token : a.refreshTokens()) {
            this.postJson("/api/auth/refresh", Map.of("refreshToken", token)).andExpect(status().isUnauthorized());
        }

        this.postJson("/api/auth/password/reset", Map.of("email", a.session().email(),
                "code", a.resetCode(), "newPassword", UUID.randomUUID().toString())).andExpect(status().isBadRequest());
        this.assertGone(a.session().accountId());

        var replacement = this.register(a.session().email(), UUID.randomUUID().toString());
        assertThat(replacement.accountId()).isNotEqualTo(a.session().accountId());
        this.sync(a.session(), a.queue()).andExpect(status().isUnauthorized());
        this.deleteAccount(a, a.password()).andExpect(status().isUnauthorized());
        this.sync(replacement, new SyncRequest(0, List.of())).andExpect(status().isOk())
                .andExpect(jsonPath("$.changes").isEmpty());
        this.assertGone(a.session().accountId());
        assertThat(this.snapshot(b.session().accountId())).isEqualTo(beforeB);
        this.sync(b.session(), b.queue()).andExpect(status().isOk()).andExpect(jsonPath("$.accepted.length()").value(3));
        this.postJson("/api/auth/refresh", Map.of("refreshToken", b.session().refreshToken())).andExpect(status().isOk());
    }

    @Test
    void committedDeletionCanBeConfirmedAfterTheResponseIsLost() throws Exception {
        var account = this.createAccount();
        var receiptId = UUID.randomUUID();
        var receipt = Map.of("receiptId", receiptId);
        String statusPath = "/api/account/deletion-status";

        this.postJson(statusPath, receipt).andExpect(status().isNotFound());
        this.deleteAccount(account, "wrong-password", receiptId).andExpect(status().isUnauthorized());
        this.postJson(statusPath, receipt).andExpect(status().isNotFound());

        // Send the request and discard its response, as a disconnected Android client would.
        this.deleteAccount(account, account.password(), receiptId);
        this.deleteAccount(account, account.password(), receiptId).andExpect(status().isUnauthorized());
        this.postJson(statusPath, receipt).andExpect(status().isNoContent());
        this.postJson(statusPath, Map.of("receiptId", UUID.randomUUID())).andExpect(status().isNotFound());
        this.assertGone(account.session().accountId());
    }

    @Test
    void failureAtFinalDeleteRollsBackEveryTableAndAllowsRetry() throws Exception {
        var a = this.createAccount();
        var b = this.createAccount();
        var beforeA = this.snapshot(a.session().accountId());
        var beforeB = this.snapshot(b.session().accountId());
        this.jdbcTemplate.execute("""
                CREATE TABLE t15_deletion_guard (owner_id VARCHAR(36) REFERENCES app_users(id))
                """);

        try {
            this.jdbcTemplate.update("INSERT INTO t15_deletion_guard VALUES (?)", a.session().accountId());
            assertThatThrownBy(() -> this.deleteAccount(a, a.password()))
                    .rootCause().isInstanceOfSatisfying(PSQLException.class, failure -> {
                        assertThat(failure.getSQLState()).isEqualTo("23503");
                        assertThat(failure.getServerErrorMessage().getConstraint()).isEqualTo("t15_deletion_guard_owner_id_fkey");
                    });
            assertThat(this.snapshot(a.session().accountId())).isEqualTo(beforeA);
            assertThat(this.snapshot(b.session().accountId())).isEqualTo(beforeB);
            this.sync(a.session(), a.queue()).andExpect(status().isOk())
                    .andExpect(jsonPath("$.changes.length()").value(4))
                    .andExpect(jsonPath("$.changes[3].entityType").value("FLASHCARD"));
        } finally {
            this.jdbcTemplate.execute("DROP TABLE t15_deletion_guard");
        }

        this.deleteAccount(a, a.password()).andExpect(status().isNoContent());
        this.assertGone(a.session().accountId());
        assertThat(this.snapshot(b.session().accountId())).isEqualTo(beforeB);
    }

    @ParameterizedTest
    @EnumSource(PendingRequest.class)
    void requestsWaitingAtDeletionCannotRestoreDataOrCreateSessions(PendingRequest request) throws Exception {
        var a = this.createAccount();
        var pending = new SyncRequest(0, List.of(this.studyChange()));

        try (var worker = Executors.newSingleThreadExecutor()) {
            var transaction = this.transactionManager.getTransaction(new DefaultTransactionDefinition());

            try {
                this.deleteAccount(a, a.password()).andExpect(status().isNoContent());
                int pid = this.jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                var blocked = worker.submit(() -> switch (request) {
                    case UPLOAD -> this.sync(a.session(), pending);
                    case LOGIN -> this.postJson("/api/auth/login",
                            Map.of("email", a.session().email(), "password", a.password()));
                    case REFRESH -> this.postJson("/api/auth/refresh", Map.of("refreshToken", a.session().refreshToken()));
                });

                await().atMost(Duration.ofSeconds(10)).until(() -> this.jdbcTemplate.queryForObject("""
                        SELECT EXISTS (SELECT 1 FROM pg_locks WHERE NOT granted AND ? = ANY(pg_blocking_pids(pid)))
                        """, Boolean.class, pid));
                this.transactionManager.commit(transaction);
                // The upload passed the JWT filter before commit. Its writer lock now finds no owner.
                blocked.get(10, TimeUnit.SECONDS).andExpect(
                        request == PendingRequest.UPLOAD ? status().isNotFound() : status().isUnauthorized());
            } finally {

                if (!transaction.isCompleted()) {
                    this.transactionManager.rollback(transaction);
                }

            }
        }

        this.sync(a.session(), pending).andExpect(status().isUnauthorized());
        this.assertGone(a.session().accountId());
    }

    private Account createAccount() throws Exception {
        String email = UUID.randomUUID() + "@example.test";
        String password = UUID.randomUUID().toString();
        var original = this.register(email, password);
        var rotated = this.authenticationService.refresh(original.refreshToken());
        var session = this.authenticationService.login(email, password);
        this.authenticationService.requestPasswordReset(email);
        var resetCode = ArgumentCaptor.forClass(String.class);
        verify(this.accountEmailSender).sendPasswordResetCode(eq(email), resetCode.capture());
        var day = LocalDate.now();
        String reviewId = UUID.randomUUID().toString();
        var queue = new SyncRequest(0, List.of(this.studyChange(),
                this.upsert(SyncEntityType.SCHEDULED_STUDY, UUID.randomUUID().toString(),
                        new ScheduledStudyRequest(day, "Física", 2, 25, 5)),
                this.upsert(SyncEntityType.REVIEW, reviewId, new ReviewScheduleResponse(reviewId, "Física", day, 0))));
        this.sync(session, queue).andExpect(status().isOk()).andExpect(jsonPath("$.accepted.length()").value(3));
        this.mockMvc.perform(post("/api/flashcards").header("Authorization", "Bearer " + session.accessToken())
                .contentType("application/json").content(this.objectMapper.writeValueAsBytes(
                        Map.of("subject", "Física", "question", "O que foi estudado?", "answer", "Energia"))))
                .andExpect(status().isCreated());
        assertThat(this.snapshot(session.accountId())).allSatisfy((table, rows) -> assertThat(rows).as(table).isNotEmpty());
        return new Account(session, password, resetCode.getValue(), queue,
                List.of(original.refreshToken(), rotated.refreshToken(), session.refreshToken()));
    }

    private AuthenticationResponse register(String email, String password) {
        this.authenticationService.register(email, password);
        var verification = ArgumentCaptor.forClass(String.class);
        verify(this.accountEmailSender, atLeastOnce()).sendVerificationCode(eq(email), verification.capture());
        return this.authenticationService.verifyEmail(email, verification.getValue());
    }

    private SyncChange studyChange() {
        return this.upsert(SyncEntityType.STUDY, UUID.randomUUID().toString(),
                new StudyRequest(LocalDate.now(), "Física", "Resumo", 25, 1));
    }

    private SyncChange upsert(SyncEntityType type, String id, Object payload) {
        return new SyncChange(UUID.randomUUID().toString(), type, id, SyncOperation.UPSERT, 0,
                this.objectMapper.valueToTree(payload));
    }

    private ResultActions sync(AuthenticationResponse session, SyncRequest queue) throws Exception {
        return this.mockMvc.perform(post("/api/sync").header("Authorization", "Bearer " + session.accessToken())
                .contentType("application/json").content(this.objectMapper.writeValueAsBytes(queue)));
    }

    private ResultActions deleteAccount(Account account, String password) throws Exception {
        return this.mockMvc.perform(delete("/api/account").header("Authorization", "Bearer " + account.session().accessToken())
                .contentType("application/json").content(this.objectMapper.writeValueAsBytes(Map.of("password", password))));
    }

    private ResultActions deleteAccount(Account account, String password, UUID receiptId) throws Exception {
        return this.mockMvc.perform(delete("/api/account")
                .header("Authorization", "Bearer " + account.session().accessToken())
                .contentType("application/json")
                .content(this.objectMapper.writeValueAsBytes(Map.of("password", password, "receiptId", receiptId))));
    }

    private ResultActions postJson(String path, Object body) throws Exception {
        return this.mockMvc.perform(post(path).contentType("application/json")
                .content(this.objectMapper.writeValueAsBytes(body)));
    }

    private Map<String, List<String>> snapshot(String owner) {
        Map<String, List<String>> rows = new LinkedHashMap<>();
        rows.put("app_users", this.jdbcTemplate.queryForList(
                "SELECT to_jsonb(t)::text FROM app_users t WHERE id = ?", String.class, owner));

        for (String table : OWNED_TABLES) {
            rows.put(table, this.jdbcTemplate.queryForList(
                    "SELECT to_jsonb(t)::text FROM " + table + " t WHERE user_id = ? ORDER BY 1", String.class, owner));
        }

        return rows;
    }

    private void assertGone(String owner) {
        assertThat(this.snapshot(owner)).allSatisfy((table, rows) -> assertThat(rows).as(table).isEmpty());
    }

    private enum PendingRequest { UPLOAD, LOGIN, REFRESH }

    private record Account(AuthenticationResponse session, String password, String resetCode, SyncRequest queue,
                           List<String> refreshTokens) {}
}
