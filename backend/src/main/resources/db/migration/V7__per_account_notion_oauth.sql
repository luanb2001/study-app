CREATE TABLE notion_connections (
    id VARCHAR(36) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    access_token_ciphertext TEXT NOT NULL,
    refresh_token_ciphertext TEXT,
    bot_id VARCHAR(64) NOT NULL,
    workspace_id VARCHAR(64) NOT NULL,
    workspace_name TEXT NOT NULL,
    owner_name TEXT NOT NULL,
    owner_email TEXT NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notion_connection_user FOREIGN KEY (user_id)
        REFERENCES app_users (id) ON DELETE CASCADE,
    CONSTRAINT uq_notion_connection_authorization UNIQUE (user_id, bot_id)
);

CREATE TABLE notion_oauth_states (
    state_hash VARCHAR(64) PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    status VARCHAR(16) NOT NULL,
    connection_id VARCHAR(36),
    expires_at TIMESTAMP NOT NULL,
    CONSTRAINT fk_notion_oauth_state_user FOREIGN KEY (user_id)
        REFERENCES app_users (id) ON DELETE CASCADE,
    CONSTRAINT fk_notion_oauth_state_connection FOREIGN KEY (connection_id)
        REFERENCES notion_connections (id) ON DELETE SET NULL
);

CREATE INDEX idx_notion_oauth_states_expiry ON notion_oauth_states (expires_at);
CREATE INDEX idx_notion_oauth_states_user ON notion_oauth_states (user_id);
