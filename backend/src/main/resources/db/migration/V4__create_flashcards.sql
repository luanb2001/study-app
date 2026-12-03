CREATE TABLE flashcards (
    id UUID PRIMARY KEY,
    user_id VARCHAR(36) NOT NULL,
    subject VARCHAR(120) NOT NULL,
    subject_key VARCHAR(240) NOT NULL,
    question VARCHAR(500) NOT NULL,
    answer VARCHAR(2000) NOT NULL,
    CONSTRAINT fk_flashcards_owner FOREIGN KEY (user_id) REFERENCES app_users (id) ON DELETE CASCADE
);

CREATE INDEX idx_flashcards_owner_subject ON flashcards (user_id, subject_key, id);
