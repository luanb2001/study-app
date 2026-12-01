INSERT INTO app_users (id, email, password_hash, email_verified) VALUES
    ('a', 'a@example.test', 'synthetic-a', TRUE), ('b', 'b@example.test', 'synthetic-b', FALSE);
INSERT INTO study_entries (id, user_id, study_date, subject, subject_key, description, duration_minutes, session_count)
    SELECT 'study-' || id, id, DATE '2026-01-01', 'SQL', 'sql', 'Resumo ' || id, 25, 1 FROM app_users;
INSERT INTO scheduled_studies (id, user_id, study_date, subject, session_count, study_minutes, break_minutes)
    SELECT 'scheduled-' || id, id, DATE '2026-02-01', 'SQL', 1, 25, 5 FROM app_users;
INSERT INTO review_schedules (id, user_id, subject, subject_key, due_date, interval_index)
    SELECT 'review-' || id, id, 'Revisão ' || id, 'revisão ' || id, DATE '2026-01-08', 1 FROM app_users;

-- A deleted entity retains its last version and change even without a live study.
INSERT INTO sync_entity_versions (user_id, entity_type, entity_id, version, deleted)
    SELECT id, 'STUDY', 'deleted-' || id, 2, TRUE FROM app_users;
INSERT INTO sync_change_log (user_id, change_id, entity_type, entity_id, operation, version)
    SELECT id, 'change-' || id, 'STUDY', 'deleted-' || id, 'DELETE', 2 FROM app_users;
INSERT INTO applied_sync_changes (user_id, change_id) SELECT user_id, change_id FROM sync_change_log;
INSERT INTO refresh_tokens (token_hash, user_id, expires_at)
    SELECT 'session-' || id, id, TIMESTAMP '2027-02-01' FROM app_users;
INSERT INTO auth_action_tokens (id, user_id, purpose, token_hash, expires_at)
    SELECT 'action-' || id, id, 'VERIFY_EMAIL', 'synthetic-hash', TIMESTAMP '2026-02-01' FROM app_users;
