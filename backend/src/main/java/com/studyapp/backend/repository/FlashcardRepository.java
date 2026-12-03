package com.studyapp.backend.repository;

import com.studyapp.backend.domain.StoredFlashcard;
import com.studyapp.backend.domain.SubjectKey;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class FlashcardRepository {
    private static final RowMapper<StoredFlashcard> FLASHCARD_ROW = (row, index) -> new StoredFlashcard(
            row.getObject("id", UUID.class), row.getString("subject"),
            row.getString("question"), row.getString("answer"));

    private final JdbcTemplate jdbcTemplate;

    public FlashcardRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void insert(String userId, StoredFlashcard flashcard) {
        this.jdbcTemplate.update("""
                INSERT INTO flashcards (id, user_id, subject, subject_key, question, answer)
                VALUES (?, ?, ?, ?, ?, ?)
                """, flashcard.id(), userId, flashcard.subject(), SubjectKey.of(flashcard.subject()),
                flashcard.question(), flashcard.answer());
    }

    public List<StoredFlashcard> list(String userId) {
        return this.jdbcTemplate.query("""
                SELECT id, subject, question, answer FROM flashcards
                WHERE user_id = ? ORDER BY subject_key, id
                """, FLASHCARD_ROW, userId);
    }

    public List<StoredFlashcard> listBySubject(String userId, String subject) {
        return this.jdbcTemplate.query("""
                SELECT id, subject, question, answer FROM flashcards
                WHERE user_id = ? AND subject_key = ? ORDER BY id
                """, FLASHCARD_ROW, userId, SubjectKey.of(subject));
    }

    public Optional<StoredFlashcard> find(String userId, UUID id) {
        return this.jdbcTemplate.query("""
                SELECT id, subject, question, answer FROM flashcards WHERE user_id = ? AND id = ?
                """, FLASHCARD_ROW, userId, id).stream().findFirst();
    }

    public boolean update(String userId, StoredFlashcard flashcard) {
        return this.jdbcTemplate.update("""
                UPDATE flashcards SET subject = ?, subject_key = ?, question = ?, answer = ?
                WHERE user_id = ? AND id = ?
                """, flashcard.subject(), SubjectKey.of(flashcard.subject()), flashcard.question(),
                flashcard.answer(), userId, flashcard.id()) == 1;
    }

    public boolean delete(String userId, UUID id) {
        return this.jdbcTemplate.update("DELETE FROM flashcards WHERE user_id = ? AND id = ?", userId, id) == 1;
    }
}
