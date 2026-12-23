-- Notion page a generated card came from, and when that page had last been edited. Cards written by hand,
-- and cards generated before this version, have neither.
ALTER TABLE flashcards ADD COLUMN source_page_id VARCHAR(36);
ALTER TABLE flashcards ADD COLUMN source_edited_at TIMESTAMP WITH TIME ZONE;
