package com.studyapp.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.ScheduledStudyRequest;
import com.studyapp.backend.api.ApiModels.StudyRequest;
import com.studyapp.backend.security.JwtTokenService;
import com.studyapp.backend.service.AccountEmailSender;
import com.studyapp.backend.service.SyncService.SyncChange;
import com.studyapp.backend.service.SyncService.SyncRequest;
import com.studyapp.backend.service.SyncService.SyncResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionDefinition;

import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;

import static com.studyapp.backend.service.SyncService.SyncEntityType.REVIEW;
import static com.studyapp.backend.service.SyncService.SyncEntityType.STUDY;
import static com.studyapp.backend.service.SyncService.SyncOperation.DELETE;
import static com.studyapp.backend.service.SyncService.SyncOperation.UPSERT;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL}", "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD}"
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class SyncConcurrencyPostgresIT {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JwtTokenService jwtTokenService;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockitoBean private AccountEmailSender accountEmailSender;
    private String token;

    @BeforeEach
    void createAccount() {
        this.token = this.newAccountToken();
    }

    @Test
    void concurrentEditsFromTheSameBaseRejectTheLosingBatch() throws Exception {
        String id = UUID.randomUUID().toString();
        this.sync(this.study(id, 0, "Inicial")).andExpect(status().isOk());
        var winner = this.study(id, 1, "Primeiro");
        var loser = this.study(id, 1, "Segundo");
        var neighbor = this.study(UUID.randomUUID().toString(), 0, "Outro");
        var race = this.race(() -> this.sync(winner).andExpect(status().isOk()),
                () -> this.sync(neighbor, loser), this.token);

        race.second().andExpect(status().isConflict())
                .andExpect(jsonPath("$.entityId").value(id))
                .andExpect(jsonPath("$.submittedVersion").value(1))
                .andExpect(jsonPath("$.currentVersion").value(2))
                .andExpect(jsonPath("$.serverOperation").value("UPSERT"))
                .andExpect(jsonPath("$.serverPayload.subject").value("Primeiro"));
        var changes = this.download(this.token, 0).changes();
        assertThat(changes).extracting("entityId").containsExactly(id, id);
        assertThat(changes).extracting("version").containsExactly(1L, 2L);
        this.sync(neighbor).andExpect(status().isOk()).andExpect(jsonPath("$.accepted[0].version").value(1));
    }

    @Test
    void concurrentCreationsWithTheSameEntityIdSeeOneVersion() throws Exception {
        String id = UUID.randomUUID().toString();
        var first = this.study(id, 0, "Primeiro");
        var second = this.study(id, 0, "Segundo");
        var race = this.race(() -> this.sync(first).andExpect(status().isOk()),
                () -> this.sync(second), this.token);
        race.second().andExpect(status().isConflict())
                .andExpect(jsonPath("$.currentVersion").value(1))
                .andExpect(jsonPath("$.serverPayload.subject").value("Primeiro"));
        var reusedId = new SyncChange(first.changeId(), STUDY, id, UPSERT, 0, second.payload());
        this.sync(reusedId).andExpect(status().isBadRequest()).andExpect(jsonPath("$.changeId").value(first.changeId()));
        var replay = this.response(this.sync(first));
        assertThat(replay.accepted()).extracting("version").containsExactly(1L);
        assertThat(replay.changes()).extracting("changeId").containsExactly(first.changeId());
    }

    @Test
    void cursorAcrossConcurrentSyncAndRestCommitsDeliversBothEventsAndPaginates() throws Exception {
        List<String> expected = new ArrayList<>();
        long cursor = 0;

        for (int offset = 0; offset < 499; offset += 100) {
            List<SyncChange> batch = new ArrayList<>();

            for (int i = offset; i < Math.min(offset + 100, 499); i++) {
                var change = this.study(UUID.randomUUID().toString(), 0, "Histórico");
                batch.add(change);
                expected.add(change.entityId());
            }

            cursor = this.response(this.request(this.token, new SyncRequest(cursor, batch))).cursor();
        }

        var first = this.study(UUID.randomUUID().toString(), 0, "Offline");
        var scheduled = new ScheduledStudyRequest(LocalDate.now(), "Direto", 1, 25, 5);
        var race = this.race(() -> this.sync(first).andExpect(status().isOk()),
                () -> this.postJson(this.token, "/api/studies/scheduled", scheduled), this.token);
        String secondId = this.body(race.second().andExpect(status().isCreated())).get("id").asText();
        expected.add(first.entityId());
        expected.add(secondId);

        var observed = race.during();
        var resumed = this.download(this.token, observed.cursor());
        List<String> delivered = new ArrayList<>();
        observed.changes().forEach(change -> delivered.add(change.entityId()));
        resumed.changes().forEach(change -> delivered.add(change.entityId()));
        assertThat(delivered.size()).as("total recebido a partir dos cursores").isEqualTo(expected.size());
        assertThat(delivered).as("entidades entregues antes e depois do commit").containsExactlyElementsOf(expected);
        assertThat(observed.cursor()).isEqualTo(cursor);
        assertThat(resumed.changes()).extracting("version").containsExactly(1L, 1L);

        var page = this.download(this.token, 0);
        assertThat(page.changes()).hasSize(500);
        assertThat(page.hasMore()).isTrue();
        assertThat(page.changes().getLast().entityId()).isEqualTo(first.entityId());
        assertThat(page.cursor()).isEqualTo(page.changes().getLast().sequence());
        var last = this.download(this.token, page.cursor());
        assertThat(last.changes()).extracting("entityId").containsExactly(secondId);
        assertThat(last.hasMore()).isFalse();
        assertThat(last.cursor()).isEqualTo(last.changes().getFirst().sequence()).isGreaterThan(page.cursor());
        var empty = this.download(this.token, last.cursor());
        assertThat(empty.changes()).isEmpty();
        assertThat(empty.cursor()).isEqualTo(last.cursor());
        assertThat(empty.hasMore()).isFalse();
    }

    @Test
    void concurrentRetryAndLateReplayKeepOriginalAcknowledgementsAndTombstone() throws Exception {
        String id = UUID.randomUUID().toString();
        var create = this.study(id, 0, "Primeiro");
        var update = this.study(id, 1, "Atualizado");
        var deletion = new SyncChange(UUID.randomUUID().toString(), STUDY, id, DELETE, 2, null);
        this.sync(create, update).andExpect(status().isOk());
        var race = this.race(() -> this.sync(deletion).andExpect(status().isOk()),
                () -> this.sync(deletion), this.token);
        race.second().andExpect(status().isOk()).andExpect(jsonPath("$.accepted[0].version").value(3));
        var replay = this.response(this.sync(create, update, deletion));
        assertThat(replay.accepted()).extracting("version").containsExactly(1L, 2L, 3L);
        assertThat(replay.changes()).extracting("changeId")
                .containsExactly(create.changeId(), update.changeId(), deletion.changeId());
        assertThat(replay.changes()).extracting("version").containsExactly(1L, 2L, 3L);
        assertThat(replay.changes().getLast().operation()).isEqualTo(DELETE);
        assertThat(replay.changes().getLast().payload().isNull()).isTrue();
        this.sync(this.study(id, 2, "Antigo")).andExpect(status().isConflict())
                .andExpect(jsonPath("$.currentVersion").value(3))
                .andExpect(jsonPath("$.serverOperation").value("DELETE"))
                .andExpect(jsonPath("$.serverPayload").doesNotExist());
        assertThat(this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM study_entries WHERE id=?", Long.class, id))
                .isZero();
    }

    @Test
    void directDeletionOfLastStudyConflictsWithConcurrentEditAndPublishesBothDeletions() throws Exception {
        var study = new StudyRequest(LocalDate.of(2024, 2, 29), "Exclusão " + UUID.randomUUID(), "", 25, 1);
        var created = this.postJson(this.token, "/api/studies", study).andExpect(status().isCreated());
        String id = this.body(created).get("id").asText();
        var race = this.race(() -> this.mockMvc.perform(delete("/api/studies/{id}", id)
                        .header("Authorization", this.token)).andExpect(status().isNoContent()),
                () -> this.sync(this.study(id, 1, "Edição offline")), this.token);
        race.second().andExpect(status().isConflict())
                .andExpect(jsonPath("$.serverOperation").value("DELETE"))
                .andExpect(jsonPath("$.currentVersion").value(2))
                .andExpect(jsonPath("$.serverPayload").doesNotExist());
        var original = race.during().changes();
        assertThat(original).extracting("entityType").containsExactly(STUDY, REVIEW);
        assertThat(original).extracting("version").containsExactly(1L, 1L);
        var deleted = this.download(this.token, race.during().cursor()).changes();
        assertThat(deleted).extracting("entityId").containsExactly(id, original.getLast().entityId());
        assertThat(deleted).extracting("operation").containsExactly(DELETE, DELETE);
        assertThat(deleted).extracting("version").containsExactly(2L, 2L);
    }

    @Test
    void directReviewUsesIntervalCommittedByConcurrentUpload() throws Exception {
        String id = UUID.randomUUID().toString();
        this.sync(this.review(id, 0, 0)).andExpect(status().isOk());
        var race = this.race(() -> this.sync(this.review(id, 1, 2)).andExpect(status().isOk()),
                () -> this.postJson(this.token, "/api/reviews/" + id + "/flashcards/complete",
                        Map.of("difficulty", "EASY")), this.token);
        race.second().andExpect(status().isOk()).andExpect(jsonPath("$.intervalIndex").value(3));
        var changes = this.download(this.token, 0).changes();
        assertThat(changes).extracting("version").containsExactly(1L, 2L, 3L);
        assertThat(changes.getLast().payload().get("intervalIndex").intValue()).isEqualTo(3);
    }

    @Test
    void separateAccountCanCommitAndReadWhileTheFirstAccountIsWriting() throws Exception {
        String otherToken = this.newAccountToken();
        var first = this.study(UUID.randomUUID().toString(), 0, "Primeiro");
        var other = this.study(UUID.randomUUID().toString(), 0, "Segundo");
        var race = this.race(() -> this.sync(first).andExpect(status().isOk()),
                () -> this.request(otherToken, new SyncRequest(0, List.of(other))), otherToken);
        race.second().andExpect(status().isOk());
        assertThat(race.during().changes()).extracting("changeId").containsExactly(other.changeId());
        assertThat(this.download(this.token, 0).changes()).extracting("changeId").containsExactly(first.changeId());
    }

    // The first HTTP write joins our open transaction. Observe the second writer either
    // committing or actually waiting for it in PostgreSQL before a third connection reads.
    private Race race(Callable<ResultActions> first, Callable<ResultActions> second, String readerToken)
            throws Exception {
        try (var workers = Executors.newFixedThreadPool(2)) {
            var held = this.transactionManager.getTransaction(new DefaultTransactionDefinition());
            try {
                first.call();
                int pid = this.jdbcTemplate.queryForObject("SELECT pg_backend_pid()", Integer.class);
                var concurrent = workers.submit(second);
                await().atMost(Duration.ofSeconds(10)).until(() -> concurrent.isDone() ||
                        this.jdbcTemplate.queryForObject("""
                                SELECT EXISTS (SELECT 1 FROM pg_locks
                                WHERE NOT granted AND ? = ANY(pg_blocking_pids(pid)))
                                """, Boolean.class, pid));
                var during = workers.submit(() -> this.download(readerToken, 0)).get(10, SECONDS);
                this.transactionManager.commit(held);
                return new Race(concurrent.get(10, SECONDS), during);
            } finally {

                if (!held.isCompleted()) {
                    this.transactionManager.rollback(held);
                }

            }
        }
    }

    private record Race(ResultActions second, SyncResponse during) {}

    private SyncChange study(String id, long base, String subject) {
        var payload = new StudyRequest(LocalDate.of(2024, 2, 29), subject, "", 25, 1);
        return new SyncChange(UUID.randomUUID().toString(), STUDY, id, UPSERT, base,
                this.objectMapper.valueToTree(payload));
    }

    private SyncChange review(String id, long base, int interval) {
        var payload = Map.of("id", id, "subject", "Revisão " + id, "dueDate", "2024-03-01", "intervalIndex", interval);
        return new SyncChange(UUID.randomUUID().toString(), REVIEW, id, UPSERT, base,
                this.objectMapper.valueToTree(payload));
    }

    private String newAccountToken() {
        return PostgresTestAccount.createToken(this.jdbcTemplate, this.jwtTokenService, UUID.randomUUID().toString());
    }

    private ResultActions sync(SyncChange... changes) throws Exception {
        return this.request(this.token, new SyncRequest(0, List.of(changes)));
    }

    private ResultActions request(String token, SyncRequest request) throws Exception {
        return this.postJson(token, "/api/sync", request);
    }

    private ResultActions postJson(String token, String path, Object request) throws Exception {
        return this.mockMvc.perform(post(path).header("Authorization", token).contentType("application/json")
                .content(this.objectMapper.writeValueAsBytes(request)));
    }

    private SyncResponse download(String token, long cursor) throws Exception {
        return this.response(this.request(token, new SyncRequest(cursor, List.of())));
    }

    private SyncResponse response(ResultActions result) throws Exception {
        return this.objectMapper.treeToValue(this.body(result.andExpect(status().isOk())), SyncResponse.class);
    }

    private JsonNode body(ResultActions result) throws Exception {
        return this.objectMapper.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }
}
