ALTER TABLE study_entries ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE scheduled_studies ALTER COLUMN user_id SET NOT NULL;
ALTER TABLE review_schedules ALTER COLUMN user_id SET NOT NULL;

ALTER TABLE study_entries
    ADD CONSTRAINT fk_study_entries_owner FOREIGN KEY (user_id) REFERENCES app_users (id);

ALTER TABLE scheduled_studies
    ADD CONSTRAINT fk_scheduled_studies_owner FOREIGN KEY (user_id) REFERENCES app_users (id);

ALTER TABLE review_schedules
    ADD CONSTRAINT fk_review_schedules_owner FOREIGN KEY (user_id) REFERENCES app_users (id);

ALTER TABLE applied_sync_changes
    ADD CONSTRAINT fk_applied_sync_changes_owner FOREIGN KEY (user_id) REFERENCES app_users (id);

ALTER TABLE sync_entity_versions
    ADD CONSTRAINT fk_sync_entity_versions_owner FOREIGN KEY (user_id) REFERENCES app_users (id);

ALTER TABLE sync_change_log
    ADD CONSTRAINT fk_sync_change_log_owner FOREIGN KEY (user_id) REFERENCES app_users (id);

ALTER TABLE refresh_tokens
    ADD CONSTRAINT fk_refresh_tokens_owner FOREIGN KEY (user_id) REFERENCES app_users (id);

ALTER TABLE auth_action_tokens
    ADD CONSTRAINT fk_auth_action_tokens_owner FOREIGN KEY (user_id) REFERENCES app_users (id);

ALTER TABLE sync_change_log
    ADD CONSTRAINT fk_sync_change_entity FOREIGN KEY (user_id, entity_type, entity_id)
    REFERENCES sync_entity_versions (user_id, entity_type, entity_id);

ALTER TABLE sync_change_log
    ADD CONSTRAINT uq_sync_change_owner_change UNIQUE (user_id, change_id);
DROP INDEX idx_sync_change_log_user_change;

ALTER TABLE applied_sync_changes
    ADD CONSTRAINT fk_applied_sync_change FOREIGN KEY (user_id, change_id)
    REFERENCES sync_change_log (user_id, change_id);
