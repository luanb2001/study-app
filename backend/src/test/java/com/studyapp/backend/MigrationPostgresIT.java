package com.studyapp.backend;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.FlywayException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;

import java.nio.file.Path;
import java.sql.SQLException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL}", "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD}"
})
class MigrationPostgresIT {
    private static final List<String> OWNED_TABLES = List.of("study_entries", "scheduled_studies",
            "review_schedules", "refresh_tokens", "auth_action_tokens", "sync_entity_versions",
            "sync_change_log", "applied_sync_changes");

    @Autowired private Flyway flyway;
    @TempDir Path directory;

    @Test
    void installsAllVersionsOnEmptyDatabase() {
        var fresh = new PostgresMigrationDatabase(this.flyway);
        assertThat(fresh.flyway.migrate().migrationsExecuted).isEqualTo(6);
        fresh.populate("owned_rows.sql");
        this.assertIntegrity(fresh.jdbcTemplate);
        this.assertUpToDate(fresh);
    }

    @Test
    void upgradesRestoredLegacyCopyAndRestoresVersionedBackup() throws Exception {
        var source = this.seedLegacy();
        var expected = this.snapshot(source.jdbcTemplate, true);
        Path before = this.directory.resolve("before.dump");
        source.dump(before);

        var copy = new PostgresMigrationDatabase(this.flyway);
        copy.restore(before);
        assertThat(this.snapshot(copy.jdbcTemplate, false)).isEqualTo(this.snapshot(source.jdbcTemplate, false));
        assertThatThrownBy(copy.flyway::migrate).isInstanceOf(FlywayException.class)
                .hasMessageContaining("non-empty");
        var firstUpgrade = Flyway.configure().configuration(copy.flyway.getConfiguration())
                .baselineOnMigrate(true).load();
        assertThat(firstUpgrade.migrate().migrationsExecuted).isEqualTo(6);
        assertThat(this.snapshot(copy.jdbcTemplate, false)).isEqualTo(expected);
        this.assertUpToDate(copy);
        this.assertIntegrity(copy.jdbcTemplate);

        Path after = this.directory.resolve("after.dump");
        copy.dump(after);
        var restored = new PostgresMigrationDatabase(this.flyway);
        restored.restore(after);
        this.assertUpToDate(restored);
        assertThat(this.snapshot(restored.jdbcTemplate, false)).isEqualTo(expected);
        this.assertIntegrity(restored.jdbcTemplate);
        Long cursor = restored.jdbcTemplate.queryForObject("SELECT MAX(change_sequence) FROM sync_change_log", Long.class);
        restored.jdbcTemplate.update("""
                INSERT INTO sync_entity_versions (user_id, entity_type, entity_id, version, deleted)
                VALUES ('a', 'STUDY', 'new-study', 1, TRUE)
                """);
        Long next = restored.jdbcTemplate.queryForObject("""
                INSERT INTO sync_change_log (user_id, change_id, entity_type, entity_id, operation, version)
                VALUES ('a', 'after-restore', 'STUDY', 'new-study', 'DELETE', 1) RETURNING change_sequence
                """, Long.class);
        assertThat(next).isGreaterThan(cursor);
    }

    @Test
    void adoptsUnversionedPostT06DatabaseWithExistingSessionAndExpandedKey() {
        var legacy = new PostgresMigrationDatabase(this.flyway);
        var jdbc = legacy.jdbcTemplate;
        // V1 is the schema.sql shipped immediately before T13, including the T06 marker.
        new ResourceDatabasePopulator(new ClassPathResource("db/migration/V1__legacy_schema.sql"))
                .execute(jdbc.getDataSource());
        legacy.populate("owned_rows.sql");
        jdbc.update("UPDATE data_migrations SET completed=TRUE WHERE name='normalized_subject_keys'");
        jdbc.update("UPDATE refresh_tokens SET session_id='original-session' WHERE user_id='a'");
        jdbc.update("UPDATE study_entries SET subject=?, subject_key=? WHERE user_id='b'",
                "İ".repeat(120), "i\u0307".repeat(120));
        var original = this.snapshot(jdbc, false);

        legacy.flyway.baseline();
        assertThat(legacy.flyway.migrate().migrationsExecuted).isEqualTo(6);
        assertThat(this.snapshot(jdbc, false)).isEqualTo(original);
        this.assertUpToDate(legacy);
    }

    @Test
    void danglingNonNullOwnerStopsUpgradeAndPreservesLegacyRowsForRetry() {
        var legacy = this.seedLegacy();
        var jdbc = legacy.jdbcTemplate;
        jdbc.update("UPDATE scheduled_studies SET user_id='unknown' WHERE id='scheduled-b'");
        var original = this.snapshot(jdbc, false);
        legacy.flyway.baseline();

        assertThatThrownBy(legacy.flyway::migrate).isInstanceOf(FlywayException.class)
                .hasStackTraceContaining("fk_scheduled_studies_owner");
        assertThat(this.snapshot(jdbc, false)).isEqualTo(original);
        assertThat(legacy.flyway.info().current().getVersion().toString()).isEqualTo("0");

        jdbc.update("UPDATE scheduled_studies SET user_id='b' WHERE id='scheduled-b'");
        assertThat(legacy.flyway.migrate().migrationsExecuted).isEqualTo(6);
        this.assertUpToDate(legacy);
    }

    @Test
    void upgradesAnExistingV3DatabaseWithOwnedRows() {
        var database = new PostgresMigrationDatabase(this.flyway);
        var previous = Flyway.configure().configuration(database.flyway.getConfiguration()).target("3").load();
        assertThat(previous.migrate().migrationsExecuted).isEqualTo(3);
        database.populate("owned_rows.sql");
        var before = this.snapshot(database.jdbcTemplate, false);

        assertThat(database.flyway.migrate().migrationsExecuted).isEqualTo(3);
        assertThat(this.snapshot(database.jdbcTemplate, false)).isEqualTo(before);
        assertThat(database.jdbcTemplate.queryForList("SELECT id FROM flashcards")).isEmpty();
        this.assertUpToDate(database);
    }

    @Test
    void publishesExistingV4CardsAfterThePreviousDownloadCursor() {
        var database = new PostgresMigrationDatabase(this.flyway);
        Flyway.configure().configuration(database.flyway.getConfiguration()).target("4").load().migrate();
        database.populate("owned_rows.sql");
        var jdbc = database.jdbcTemplate;
        var id = java.util.UUID.randomUUID();
        long cursor = jdbc.queryForObject("SELECT MAX(change_sequence) FROM sync_change_log", Long.class);
        jdbc.update("""
                INSERT INTO flashcards (id, user_id, subject, subject_key, question, answer)
                VALUES (?, 'a', 'SQL', 'sql', 'Aspas?', ?)
                """, id, "Uma resposta com \"aspas\".");

        database.flyway.migrate();
        assertThat(jdbc.queryForList("""
                SELECT payload::jsonb ->> 'answer' FROM sync_change_log
                WHERE user_id='a' AND entity_type='FLASHCARD' AND entity_id=? AND change_sequence>?
                  AND operation='UPSERT' AND version=1
                """, String.class, id.toString(), cursor)).containsExactly("Uma resposta com \"aspas\".");
        assertThat(jdbc.queryForObject("""
                SELECT version FROM sync_entity_versions WHERE user_id='a' AND entity_type='FLASHCARD'
                  AND entity_id=? AND deleted=false
                """, Long.class, id.toString())).isEqualTo(1L);
        this.assertUpToDate(database);
    }

    private PostgresMigrationDatabase seedLegacy() {
        var legacy = new PostgresMigrationDatabase(this.flyway);
        legacy.populate("pre_t06.sql");
        legacy.populate("owned_rows.sql");
        legacy.populate("unowned_rows.sql");
        return legacy;
    }

    private void assertUpToDate(PostgresMigrationDatabase database) {
        database.flyway.validate();
        assertThat(database.flyway.info().current().getVersion().toString()).isEqualTo("6");
        assertThat(database.flyway.migrate().migrationsExecuted).isZero();
    }

    private Map<String, List<String>> snapshot(JdbcTemplate jdbc, boolean onlyOwned) {
        var rows = new LinkedHashMap<String, List<String>>();
        rows.put("app_users", jdbc.queryForList("SELECT to_jsonb(u)::text FROM app_users u ORDER BY id", String.class));

        for (String table : OWNED_TABLES) {
            // Pre-T11 refresh tokens acquire a nullable session_id. Compare all populated fields.
            String query = "SELECT jsonb_strip_nulls(to_jsonb(t))::text FROM " + table + " t";
            String filter = onlyOwned ? " WHERE user_id IS NOT NULL" : "";
            rows.put(table, jdbc.queryForList(query + filter + " ORDER BY 1", String.class));
        }

        return rows;
    }

    private void assertIntegrity(JdbcTemplate jdbc) {

        for (String table : OWNED_TABLES) {
            String update = "UPDATE " + table + " SET user_id=? WHERE user_id='a'";
            this.assertViolation(() -> jdbc.update(update, "unknown"), "23503");
            this.assertViolation(() -> jdbc.update(update, (String) null), "23502");
        }

        this.assertViolation(() -> jdbc.update("DELETE FROM app_users WHERE id='a'"), "23503");
        this.assertViolation(() -> jdbc.update("""
                INSERT INTO applied_sync_changes (user_id, change_id) VALUES ('b', 'change-a')
                """), "23503");
        this.assertViolation(() -> jdbc.update("""
                UPDATE sync_change_log SET entity_id='deleted-b' WHERE user_id='a'
                """), "23503");

        String review = """
                INSERT INTO review_schedules (id, user_id, subject, subject_key, due_date, interval_index)
                VALUES (?, ?, 'Revisão a', 'revisão a', CURRENT_DATE, 0)
                """;
        this.assertViolation(() -> jdbc.update(review, "duplicate", "a"), "23505");
        assertThat(jdbc.update(review, "same-subject", "b")).isOne();
        jdbc.update("DELETE FROM review_schedules WHERE id='same-subject'");
    }

    private void assertViolation(Runnable write, String sqlState) {
        assertThatThrownBy(write::run).isInstanceOf(DataIntegrityViolationException.class)
                .rootCause().isInstanceOfSatisfying(SQLException.class,
                        exception -> assertThat(exception.getSQLState()).isEqualTo(sqlState));
    }
}
