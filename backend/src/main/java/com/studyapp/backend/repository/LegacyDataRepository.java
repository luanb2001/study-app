package com.studyapp.backend.repository;

import com.studyapp.backend.domain.SubjectKey;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowCallbackHandler;

import java.util.ArrayList;

public class LegacyDataRepository {
    private final JdbcTemplate jdbcTemplate;

    public LegacyDataRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void removeUnownedRecords() {
        this.jdbcTemplate.update("DELETE FROM study_entries WHERE user_id IS NULL");
        this.jdbcTemplate.update("DELETE FROM scheduled_studies WHERE user_id IS NULL");
        this.jdbcTemplate.update("DELETE FROM review_schedules WHERE user_id IS NULL");
    }

    public void dropLegacyGlobalReviewSubjectConstraint() {
        this.jdbcTemplate.query("""
                SELECT tc.CONSTRAINT_NAME
                FROM INFORMATION_SCHEMA.TABLE_CONSTRAINTS tc
                JOIN INFORMATION_SCHEMA.KEY_COLUMN_USAGE kcu
                  ON tc.CONSTRAINT_CATALOG = kcu.CONSTRAINT_CATALOG
                 AND tc.CONSTRAINT_SCHEMA = kcu.CONSTRAINT_SCHEMA
                 AND tc.CONSTRAINT_NAME = kcu.CONSTRAINT_NAME
                 AND tc.TABLE_NAME = kcu.TABLE_NAME
                WHERE tc.TABLE_SCHEMA = CURRENT_SCHEMA()
                  AND LOWER(tc.TABLE_NAME) = 'review_schedules'
                  AND tc.CONSTRAINT_TYPE = 'UNIQUE'
                GROUP BY tc.CONSTRAINT_NAME
                HAVING COUNT(*) = 1 AND LOWER(MIN(kcu.COLUMN_NAME)) = 'subject_key'
                """, (rs, row) -> rs.getString(1)).forEach(constraint -> {
            String safeName = constraint.replace("\"", "\"\"");
            this.jdbcTemplate.execute("ALTER TABLE review_schedules DROP CONSTRAINT \"" + safeName + "\"");
        });
    }

    public boolean subjectKeyMigrationPending() {
        Boolean completed = this.jdbcTemplate.queryForObject(
                "SELECT completed FROM data_migrations WHERE name = 'normalized_subject_keys' FOR UPDATE", Boolean.class);

        return Boolean.FALSE.equals(completed);
    }

    public void migrateSubjectKeys() {
        this.jdbcTemplate.execute("ALTER TABLE study_entries ALTER COLUMN subject_key SET DATA TYPE VARCHAR(240)");
        this.jdbcTemplate.execute("ALTER TABLE review_schedules ALTER COLUMN subject_key SET DATA TYPE VARCHAR(240)");
        this.jdbcTemplate.query("SELECT id, subject, subject_key FROM study_entries", (RowCallbackHandler) row -> {
            String key = SubjectKey.of(row.getString("subject"));

            if (!key.equals(row.getString("subject_key"))) {
                this.jdbcTemplate.update("UPDATE study_entries SET subject_key = ? WHERE id = ?", key, row.getString("id"));
            }

        });

        this.migrateReviewKeys();
        this.jdbcTemplate.update("UPDATE data_migrations SET completed = TRUE WHERE name = 'normalized_subject_keys'");
    }

    private void migrateReviewKeys() {
        var changes = new ArrayList<ReviewKeyChange>();
        this.jdbcTemplate.query("SELECT id, subject, subject_key FROM review_schedules", (RowCallbackHandler) row -> {
            String key = SubjectKey.of(row.getString("subject"));

            if (!key.equals(row.getString("subject_key"))) {
                changes.add(new ReviewKeyChange(row.getString("id"), key));
            }

        });

        // Vacate legacy keys before assigning final keys. A literal subject may itself start with an owner prefix.
        for (ReviewKeyChange change : changes) {
            this.jdbcTemplate.update("UPDATE review_schedules SET subject_key = ? WHERE id = ?", " " + change.id(), change.id());
        }

        for (ReviewKeyChange change : changes) {
            try {
                this.jdbcTemplate.update("UPDATE review_schedules SET subject_key = ? WHERE id = ?", change.key(), change.id());
            } catch (DuplicateKeyException exception) {
                throw new IllegalStateException("Multiple review IDs normalize to one subject for the same account. "
                        + "Reconcile review " + change.id() + " before restarting the migration.", exception);
            }
        }

    }

    private record ReviewKeyChange(String id, String key) {}
}
