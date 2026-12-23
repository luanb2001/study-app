-- Notion pages linked to a subject, synchronized like the other study records.
-- The connection has no foreign key: a link of a disconnected account stays and is shown as such.
CREATE TABLE subject_notion_sources (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    subject VARCHAR(120) NOT NULL,
    subject_key VARCHAR(240) NOT NULL,
    connection_id VARCHAR(36) NOT NULL,
    page_id VARCHAR(36) NOT NULL,
    page_title VARCHAR(200) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_subject_notion_sources_owner FOREIGN KEY (user_id)
        REFERENCES app_users (id) ON DELETE CASCADE
);

CREATE INDEX idx_subject_notion_sources_owner_subject ON subject_notion_sources (user_id, subject_key);
