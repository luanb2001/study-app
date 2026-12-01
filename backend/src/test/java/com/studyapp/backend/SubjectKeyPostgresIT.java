package com.studyapp.backend;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.StudyRequest;
import com.studyapp.backend.security.JwtTokenService;
import com.studyapp.backend.service.AccountEmailSender;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL}", "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD}"
})
@AutoConfigureMockMvc
@Transactional
class SubjectKeyPostgresIT {
    @Autowired
    private JdbcTemplate jdbcTemplate;
    @Autowired
    private Flyway flyway;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;
    @Autowired
    private JwtTokenService jwtTokenService;
    @MockitoBean
    private AccountEmailSender accountEmailSender;

    private final String owner = UUID.randomUUID().toString();
    private final String other = UUID.randomUUID().toString();
    private final LocalDate date = LocalDate.of(2024, 2, 29);

    @Test
    void restAndSyncShareHistoryCountAndReviewLifecycle() throws Exception {
        String token = this.token(this.owner);
        String otherToken = this.token(this.other);
        String restId = this.postStudy(token, "  ÁlGeBrA  ");
        this.postStudy(otherToken, "álgebra");
        String syncId = UUID.randomUUID().toString();
        this.upload(token, "STUDY", syncId, 0, this.study(" ÁLGEBRA "));
        String reviewId = this.jdbcTemplate.queryForObject("SELECT id FROM review_schedules WHERE user_id = ?", String.class, this.owner);
        this.upload(token, "REVIEW", reviewId, 1, Map.of("id", reviewId, "subject", "áLgEbRa",
                "dueDate", this.date, "intervalIndex", 2));

        this.mockMvc.perform(get("/api/subjects/{subject}/studies", " Álgebra ").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
        this.mockMvc.perform(get("/api/studies/summary").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.subjectCount").value(1));
        this.deleteStudy(token, restId);
        this.mockMvc.perform(get("/api/reviews").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].id").value(reviewId))
                .andExpect(jsonPath("$[0].intervalIndex").value(2));
        this.deleteStudy(token, syncId);
        this.mockMvc.perform(get("/api/reviews").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        this.mockMvc.perform(get("/api/studies/summary").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.subjectCount").value(0));
        this.mockMvc.perform(get("/api/reviews").header("Authorization", otherToken))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test
    void acceptsMaximumSubjectOnBothWritePaths() throws Exception {
        String subject = "İ".repeat(120);
        String token = this.token(this.owner);
        this.postStudy(token, subject);
        String reviewId = this.jdbcTemplate.queryForObject("SELECT id FROM review_schedules WHERE user_id=?", String.class, this.owner);
        this.upload(token, "REVIEW", reviewId, 1, Map.of("id", reviewId, "subject", subject,
                "dueDate", this.date, "intervalIndex", 1));
        this.upload(token, "STUDY", UUID.randomUUID().toString(), 0, this.study(subject));
        this.mockMvc.perform(get("/api/subjects/{subject}/studies", subject).header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2));
    }

    @Test
    void rejectsSyncedReviewBeyondTheSubjectLimit() throws Exception {
        String id = UUID.randomUUID().toString();
        var payload = Map.of("id", id, "subject", "a".repeat(121), "dueDate", this.date, "intervalIndex", 0);
        var change = Map.of("changeId", UUID.randomUUID().toString(), "entityType", "REVIEW", "entityId", id,
                "operation", "UPSERT", "baseVersion", 0, "payload", payload);
        this.mockMvc.perform(post("/api/sync").header("Authorization", this.token(this.owner))
                        .contentType("application/json").content(this.objectMapper.writeValueAsBytes(Map.of("changes", List.of(change)))))
                .andExpect(status().isBadRequest());
        assertThat(this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM review_schedules WHERE user_id=?", Integer.class, this.owner))
                .isZero();
    }

    @Test
    void syncDeletesRestRecordsAndPublishesBothTombstones() throws Exception {
        String token = this.token(this.owner);
        String studyId = this.postStudy(token, " Física ");
        String reviewId = this.jdbcTemplate.queryForObject("SELECT id FROM review_schedules WHERE user_id=?", String.class, this.owner);
        var changes = List.of(this.deletion("STUDY", studyId), this.deletion("REVIEW", reviewId));
        this.mockMvc.perform(post("/api/sync").header("Authorization", token).contentType("application/json")
                        .content(this.objectMapper.writeValueAsBytes(Map.of("changes", changes))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accepted.length()").value(2));
        assertThat(this.jdbcTemplate.queryForList("SELECT entity_id FROM sync_change_log WHERE user_id=? AND operation='DELETE'",
                String.class, this.owner)).containsExactlyInAnyOrder(studyId, reviewId);
        this.mockMvc.perform(get("/api/subjects/{subject}/studies", "FÍSICA").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
        this.mockMvc.perform(get("/api/reviews").header("Authorization", token))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(0));
    }

    private Map<String, Object> deletion(String type, String id) {
        return Map.of("changeId", UUID.randomUUID().toString(), "entityType", type, "entityId", id,
                "operation", "DELETE", "baseVersion", 1);
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void upgradesLegacyColumnsAndKeysWithoutChangingDisplayNamesOrIdentities() {
        var legacy = this.legacyDatabase();
        String expanded = "İ".repeat(120);
        String key = "i\u0307".repeat(120);
        String studyId = this.legacyStudy(expanded, "x".repeat(120));
        String reviewId = this.legacyReview(this.owner, expanded, "x".repeat(200));
        String mixed = this.legacyStudy("  CiÊnCiA  ", this.owner + ":ciência");
        String plain = this.legacyStudy("Ciência", "ciência");
        String first = this.legacyReview(this.owner, " Ciência ", this.owner + ":ciência");
        String literal = this.legacyReview(this.owner, this.owner + ":ciência", "old-literal");
        String otherReview = this.legacyReview(this.other, "CIÊNCIA", this.other + ":ciência");

        String oldSyncSubject = "A".repeat(83);
        String oldSyncStudy = this.legacyStudy(oldSyncSubject, this.owner + ":" + "a".repeat(83));
        this.jdbcTemplate.execute("ALTER TABLE review_schedules ADD CONSTRAINT legacy_subject_only UNIQUE (subject_key)");
        this.jdbcTemplate.update("""
                INSERT INTO sync_entity_versions(user_id, entity_type, entity_id, version, deleted)
                VALUES (?, 'REVIEW', ?, 7, FALSE)
                """, this.owner, first);

        legacy.flyway.migrate();
        assertThat(legacy.flyway.migrate().migrationsExecuted).isZero();

        assertThat(this.jdbcTemplate.queryForMap("SELECT subject, subject_key FROM study_entries WHERE id=?", studyId))
                .containsEntry("subject", expanded).containsEntry("subject_key", key);
        assertThat(this.jdbcTemplate.queryForMap("SELECT subject, subject_key, interval_index FROM review_schedules WHERE id=?", reviewId))
                .containsEntry("subject", expanded).containsEntry("subject_key", key).containsEntry("interval_index", 2);
        assertThat(this.jdbcTemplate.queryForList("SELECT id FROM study_entries WHERE user_id=? AND subject_key='ciência'",
                String.class, this.owner)).containsExactlyInAnyOrder(mixed, plain);
        assertThat(this.reviewKey(first)).isEqualTo("ciência");
        assertThat(this.jdbcTemplate.queryForObject("SELECT subject_key FROM study_entries WHERE id=?", String.class, oldSyncStudy))
                .isEqualTo("a".repeat(83));
        assertThat(this.jdbcTemplate.queryForObject("""
                SELECT version FROM sync_entity_versions WHERE user_id=? AND entity_type='REVIEW' AND entity_id=?
                """, Long.class, this.owner, first)).isEqualTo(7L);
        assertThat(this.reviewKey(literal)).isEqualTo(this.owner + ":ciência");
        assertThat(this.reviewKey(otherReview)).isEqualTo("ciência");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void ambiguousReviewIdentitiesRollBackTheMigration() {
        var legacy = this.legacyDatabase();
        String study = this.legacyStudy("Kotlin", this.owner + ":kotlin");
        String first = this.legacyReview(this.owner, " Kotlin ", "kotlin");
        String second = this.legacyReview(this.owner, "KOTLIN", this.owner + ":kotlin");

        assertThatThrownBy(legacy.flyway::migrate).isInstanceOf(FlywayException.class)
                .hasStackTraceContaining("Multiple review IDs");
        assertThat(this.reviewKey(first)).isEqualTo("kotlin");
        assertThat(this.reviewKey(second)).isEqualTo(this.owner + ":kotlin");
        assertThat(this.jdbcTemplate.queryForObject("SELECT subject_key FROM study_entries WHERE id=?", String.class, study))
                .isEqualTo(this.owner + ":kotlin");
    }

    private PostgresMigrationDatabase legacyDatabase() {
        var legacy = new PostgresMigrationDatabase(this.flyway);
        legacy.populate("pre_t06.sql");
        legacy.flyway.baseline();
        this.jdbcTemplate = legacy.jdbcTemplate;
        PostgresTestAccount.create(this.jdbcTemplate, this.owner);
        PostgresTestAccount.create(this.jdbcTemplate, this.other);
        return legacy;
    }

    private String legacyStudy(String subject, String key) {
        String id = UUID.randomUUID().toString();
        this.jdbcTemplate.update("""
                INSERT INTO study_entries(id,user_id,study_date,subject,subject_key,description,duration_minutes,session_count)
                VALUES (?,?,?,?,?,'legacy',25,1)
                """, id, this.owner, this.date, subject, key);
        return id;
    }

    private String legacyReview(String owner, String subject, String key) {
        String id = UUID.randomUUID().toString();
        this.jdbcTemplate.update("""
                INSERT INTO review_schedules(id,user_id,subject,subject_key,due_date,interval_index)
                VALUES (?,?,?,?,?,2)
                """, id, owner, subject, key, this.date);
        return id;
    }

    private String reviewKey(String id) {
        return this.jdbcTemplate.queryForObject("SELECT subject_key FROM review_schedules WHERE id=?", String.class, id);
    }

    private String token(String owner) {
        return PostgresTestAccount.createToken(this.jdbcTemplate, this.jwtTokenService, owner);
    }

    private StudyRequest study(String subject) {
        return new StudyRequest(this.date, subject, "Resumo", 25, 1);
    }

    private String postStudy(String token, String subject) throws Exception {
        var result = this.mockMvc.perform(post("/api/studies").header("Authorization", token)
                        .contentType("application/json").content(this.objectMapper.writeValueAsBytes(this.study(subject))))
                .andExpect(status().isCreated()).andReturn();
        return this.objectMapper.readTree(result.getResponse().getContentAsByteArray()).get("id").asText();
    }

    private void deleteStudy(String token, String id) throws Exception {
        this.mockMvc.perform(delete("/api/studies/{id}", id).header("Authorization", token))
                .andExpect(status().isNoContent());
    }

    private void upload(String token, String type, String id, int version, Object payload) throws Exception {
        var change = Map.of("changeId", UUID.randomUUID().toString(), "entityType", type, "entityId", id,
                "operation", "UPSERT", "baseVersion", version, "payload", payload);
        this.mockMvc.perform(post("/api/sync").header("Authorization", token).contentType("application/json")
                        .content(this.objectMapper.writeValueAsBytes(Map.of("cursor", 0, "changes", List.of(change)))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.accepted.length()").value(1));
    }
}
