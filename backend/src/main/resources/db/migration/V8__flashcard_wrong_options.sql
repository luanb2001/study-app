-- The three wrong choices of a multiple-choice card, as a JSON array of text. Older cards keep an empty list.
ALTER TABLE flashcards ADD COLUMN wrong_options VARCHAR(8000) NOT NULL DEFAULT '[]';
