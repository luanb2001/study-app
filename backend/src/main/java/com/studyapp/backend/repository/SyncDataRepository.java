package com.studyapp.backend.repository;

import com.studyapp.backend.domain.SubjectKey;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.ReviewScheduleResponse;
import com.studyapp.backend.api.ApiModels.ScheduledStudyRequest;
import com.studyapp.backend.api.ApiModels.StudyRequest;
import com.studyapp.backend.api.ApiModels.SubjectNotionSourceRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class SyncDataRepository {
    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;

    public SyncDataRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public Optional<String> lockAccountForWrite(String userId) {
        return this.jdbcTemplate.queryForList("SELECT id FROM app_users WHERE id = ? FOR UPDATE",
                String.class, userId).stream().findFirst();
    }

    public Optional<ChangeRow> loggedChange(String userId, String changeId) {
        return this.jdbcTemplate.query("""
                SELECT change_sequence, change_id, entity_type, entity_id, operation, version, payload
                FROM sync_change_log WHERE user_id = ? AND change_id = ?
                ORDER BY change_sequence DESC FETCH FIRST 1 ROW ONLY
                """, this::mapChange, userId, changeId).stream().findFirst();
    }

    public EntityState entityState(String userId, String entityType, String entityId) {
        return this.jdbcTemplate.query("""
                SELECT version, deleted FROM sync_entity_versions
                WHERE user_id = ? AND entity_type = ? AND entity_id = ?
                """, (rs, row) -> new EntityState(
                rs.getLong("version"), rs.getBoolean("deleted")),
                userId, entityType, entityId).stream().findFirst().orElse(new EntityState(0, false));

    }

    public JsonNode currentPayload(String userId, String entityType, String entityId) {
        String table = this.tableFor(entityType);

        return this.jdbcTemplate.query("SELECT * FROM " + table + " WHERE id = ? AND user_id = ?",
                (rs, row) -> this.payloadFor(entityType, rs), entityId, userId)
                .stream().findFirst().orElse(null);

    }

    private JsonNode payloadFor(String entityType, java.sql.ResultSet rs) throws java.sql.SQLException {

        return switch (entityType) {
            case "STUDY" -> this.objectMapper.valueToTree(Map.of(
                    "date", rs.getObject("study_date", LocalDate.class),
                    "subject", rs.getString("subject"),
                    "description", rs.getString("description"),
                    "durationMinutes", rs.getInt("duration_minutes"),
                    "sessionCount", rs.getInt("session_count")));
            case "SCHEDULED_STUDY" -> this.objectMapper.valueToTree(Map.of(
                    "date", rs.getObject("study_date", LocalDate.class),
                    "subject", rs.getString("subject"),
                    "sessionCount", rs.getInt("session_count"),
                    "studyMinutes", rs.getInt("study_minutes"),
                    "breakMinutes", rs.getInt("break_minutes")));
            case "REVIEW" -> this.objectMapper.valueToTree(Map.of(
                    "id", rs.getString("id"),
                    "subject", rs.getString("subject"),
                    "dueDate", rs.getObject("due_date", LocalDate.class),
                    "intervalIndex", rs.getInt("interval_index")));
            case "SUBJECT_NOTION_SOURCE" -> this.objectMapper.valueToTree(Map.of(
                    "subject", rs.getString("subject"),
                    "connectionId", rs.getString("connection_id"),
                    "pageId", rs.getString("page_id"),
                    "pageTitle", rs.getString("page_title")));
            default -> throw new IllegalArgumentException("Unknown sync entity: " + entityType);
        };

    }

    /** Links of the subject other than [excludedId], which is the one being saved. */
    public int countSubjectNotionSources(String userId, String subject, String excludedId) {
        Integer count = this.jdbcTemplate.queryForObject("""
                SELECT COUNT(*) FROM subject_notion_sources WHERE user_id = ? AND subject_key = ? AND id <> ?
                """, Integer.class, userId, SubjectKey.of(subject), excludedId);
        return count == null ? 0 : count;
    }

    public void upsertSubjectNotionSource(String userId, String id, SubjectNotionSourceRequest source) {
        int updated = this.jdbcTemplate.update("""
                UPDATE subject_notion_sources SET subject = ?, subject_key = ?, connection_id = ?, page_id = ?,
                    page_title = ?
                WHERE id = ? AND user_id = ?
                """, source.subject().trim(), SubjectKey.of(source.subject()), source.connectionId(),
                source.pageId(), source.pageTitle(), id, userId);

        if (updated == 0) {
            this.jdbcTemplate.update("""
                    INSERT INTO subject_notion_sources
                    (id, user_id, subject, subject_key, connection_id, page_id, page_title)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, id, userId, source.subject().trim(), SubjectKey.of(source.subject()),
                    source.connectionId(), source.pageId(), source.pageTitle());
        }

    }

    public void upsertStudy(String userId, String id, StudyRequest study) {
        String subjectKey = SubjectKey.of(study.subject());
        int updated = this.jdbcTemplate.update("""
                UPDATE study_entries SET study_date = ?, subject = ?, subject_key = ?,
                    description = ?, duration_minutes = ?, session_count = ?
                WHERE id = ? AND user_id = ?
                """, study.date(), study.subject().trim(), subjectKey,
                study.description() == null ? "" : study.description(), study.durationMinutes(),
                study.sessionCount(), id, userId);

        if (updated == 0) {
            this.jdbcTemplate.update("""
                    INSERT INTO study_entries
                    (id, user_id, study_date, subject, subject_key, description,
                     duration_minutes, session_count)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                    """, id, userId, study.date(), study.subject().trim(), subjectKey,
                    study.description() == null ? "" : study.description(),
                    study.durationMinutes(), study.sessionCount());
        }

    }

    public void upsertScheduledStudy(String userId, String id, ScheduledStudyRequest study) {
        int updated = this.jdbcTemplate.update("""
                UPDATE scheduled_studies SET study_date = ?, subject = ?, session_count = ?,
                    study_minutes = ?, break_minutes = ? WHERE id = ? AND user_id = ?
                """, study.date(), study.subject().trim(), study.sessionCount(),
                study.studyMinutes(), study.breakMinutes(), id, userId);

        if (updated == 0) {
            this.jdbcTemplate.update("""
                    INSERT INTO scheduled_studies
                    (id, user_id, study_date, subject, session_count, study_minutes, break_minutes)
                    VALUES (?, ?, ?, ?, ?, ?, ?)
                    """, id, userId, study.date(), study.subject().trim(), study.sessionCount(),
                    study.studyMinutes(), study.breakMinutes());
        }

    }

    public void upsertReview(String userId, String id, ReviewScheduleResponse review) {
        String subjectKey = SubjectKey.of(review.subject());
        int updated = this.jdbcTemplate.update("""
                UPDATE review_schedules SET subject = ?, subject_key = ?, due_date = ?, interval_index = ?
                WHERE id = ? AND user_id = ?
                """, review.subject().trim(), subjectKey, review.dueDate(), review.intervalIndex(),
                id, userId);

        if (updated == 0) {
            this.jdbcTemplate.update("""
                    INSERT INTO review_schedules
                    (id, user_id, subject, subject_key, due_date, interval_index)
                    VALUES (?, ?, ?, ?, ?, ?)
                    """, id, userId, review.subject().trim(), subjectKey,
                    review.dueDate(), review.intervalIndex());
        }

    }

    public void deleteEntity(String userId, String entityType, String entityId) {
        this.jdbcTemplate.update("DELETE FROM " + this.tableFor(entityType) + " WHERE id = ? AND user_id = ?",
                entityId, userId);
    }

    public void saveVersion(
            String userId, String entityType, String entityId, long version, boolean deleted) {
        int updated = this.jdbcTemplate.update("""
                UPDATE sync_entity_versions SET version = ?, deleted = ?
                WHERE user_id = ? AND entity_type = ? AND entity_id = ?
                """, version, deleted, userId, entityType, entityId);

        if (updated == 0) {
            this.jdbcTemplate.update("""
                    INSERT INTO sync_entity_versions
                    (user_id, entity_type, entity_id, version, deleted) VALUES (?, ?, ?, ?, ?)
                    """, userId, entityType, entityId, version, deleted);
        }

    }

    public void markApplied(String userId, String changeId) {
        this.jdbcTemplate.update("INSERT INTO applied_sync_changes (user_id, change_id) VALUES (?, ?)",
                userId, changeId);
    }

    public void appendChange(
            String userId, String changeId, String entityType, String entityId,
            String operation, long version, String payload) {
        this.jdbcTemplate.update("""
                INSERT INTO sync_change_log
                (user_id, change_id, entity_type, entity_id, operation, version, payload)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, userId, changeId, entityType, entityId, operation, version, payload);
    }

    public List<ChangeRow> changesAfter(String userId, long cursor, int limit) {
        return this.jdbcTemplate.query("""
                SELECT change_sequence, change_id, entity_type, entity_id, operation, version, payload
                FROM sync_change_log WHERE user_id = ? AND change_sequence > ?
                ORDER BY change_sequence FETCH FIRST ? ROWS ONLY
                """, this::mapChange, userId, cursor, limit);
    }

    private ChangeRow mapChange(ResultSet rs, int row) throws SQLException {
        return new ChangeRow(rs.getLong("change_sequence"), rs.getString("change_id"),
                rs.getString("entity_type"), rs.getString("entity_id"), rs.getString("operation"),
                rs.getLong("version"), this.parsePayload(rs.getString("payload")));
    }

    private JsonNode parsePayload(String payload) {
        if (payload == null) return null;
        try {
            return this.objectMapper.readTree(payload);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored sync payload is invalid.", exception);
        }
    }

    private String tableFor(String entityType) {

        return switch (entityType) {
            case "STUDY" -> "study_entries";
            case "SCHEDULED_STUDY" -> "scheduled_studies";
            case "REVIEW" -> "review_schedules";
            case "SUBJECT_NOTION_SOURCE" -> "subject_notion_sources";
            default -> throw new IllegalArgumentException("Unknown sync entity: " + entityType);
        };

    }

    public record EntityState(long version, boolean deleted) {}

    public record ChangeRow(
            long sequence, String changeId, String entityType, String entityId,
            String operation, long version, JsonNode payload) {}
}
