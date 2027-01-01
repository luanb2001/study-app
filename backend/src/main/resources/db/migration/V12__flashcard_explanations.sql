-- Why the answer is right, then why each wrong option is wrong, as a JSON array of four texts in the order of
-- wrong_options. Older cards, and cards changed by hand, keep an empty list.
ALTER TABLE flashcards ADD COLUMN explanations VARCHAR(8000) NOT NULL DEFAULT '[]';
