package com.studyapp.backend.repository;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.domain.StoredFlashcard;
import com.studyapp.backend.domain.SubjectKey;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class FlashcardRepository {
    private static final TypeReference<List<String>> OPTIONS = new TypeReference<>() {};
    private static final String COLUMNS =
            "id, subject, question, answer, wrong_options, short_answer, source_page_id, source_edited_at, "
                    + "explanations";

    private final JdbcTemplate jdbcTemplate;
    private final ObjectMapper objectMapper;
    private final RowMapper<StoredFlashcard> flashcardRow = (row, index) -> new StoredFlashcard(
            row.getObject("id", UUID.class), row.getString("subject"), row.getString("question"),
            row.getString("answer"), this.readOptions(row.getString("wrong_options")), row.getString("short_answer"),
            row.getString("source_page_id"), this.readInstant(row.getObject("source_edited_at", OffsetDateTime.class)),
            this.readOptions(row.getString("explanations")));

    public FlashcardRepository(JdbcTemplate jdbcTemplate, ObjectMapper objectMapper) {
        this.jdbcTemplate = jdbcTemplate;
        this.objectMapper = objectMapper;
    }

    public void insert(String userId, StoredFlashcard flashcard) {
        this.jdbcTemplate.update("""
                INSERT INTO flashcards (id, user_id, subject, subject_key, question, answer, wrong_options, short_answer,
                                        source_page_id, source_edited_at, explanations)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, flashcard.id(), userId, flashcard.subject(), SubjectKey.of(flashcard.subject()),
                flashcard.question(), flashcard.answer(), this.writeOptions(flashcard.wrongOptions()),
                flashcard.shortAnswer(), flashcard.sourcePageId(), this.writeInstant(flashcard.sourceEditedAt()),
                this.writeOptions(flashcard.explanations()));
    }

    public List<StoredFlashcard> list(String userId) {
        return this.jdbcTemplate.query("SELECT " + COLUMNS + """
                 FROM flashcards
                WHERE user_id = ? ORDER BY subject_key, id
                """, this.flashcardRow, userId);
    }

    public List<StoredFlashcard> listBySubject(String userId, String subject) {
        return this.jdbcTemplate.query("SELECT " + COLUMNS + """
                 FROM flashcards
                WHERE user_id = ? AND subject_key = ? ORDER BY id
                """, this.flashcardRow, userId, SubjectKey.of(subject));
    }

    public Optional<StoredFlashcard> find(String userId, UUID id) {
        return this.jdbcTemplate.query("SELECT " + COLUMNS + " FROM flashcards WHERE user_id = ? AND id = ?",
                this.flashcardRow, userId, id).stream().findFirst();
    }

    public boolean update(String userId, StoredFlashcard flashcard) {
        return this.jdbcTemplate.update("""
                UPDATE flashcards SET subject = ?, subject_key = ?, question = ?, answer = ?, wrong_options = ?,
                       short_answer = ?, source_page_id = ?, source_edited_at = ?, explanations = ?
                WHERE user_id = ? AND id = ?
                """, flashcard.subject(), SubjectKey.of(flashcard.subject()), flashcard.question(),
                flashcard.answer(), this.writeOptions(flashcard.wrongOptions()), flashcard.shortAnswer(),
                flashcard.sourcePageId(), this.writeInstant(flashcard.sourceEditedAt()),
                this.writeOptions(flashcard.explanations()), userId, flashcard.id()) == 1;
    }

    public boolean delete(String userId, UUID id) {
        return this.jdbcTemplate.update("DELETE FROM flashcards WHERE user_id = ? AND id = ?", userId, id) == 1;
    }

    private OffsetDateTime writeInstant(Instant instant) {
        return instant == null ? null : instant.atOffset(ZoneOffset.UTC);
    }

    private Instant readInstant(OffsetDateTime time) {
        return time == null ? null : time.toInstant();
    }

    private String writeOptions(List<String> options) {
        try {
            return this.objectMapper.writeValueAsString(options);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Could not serialize the flashcard options.", exception);
        }
    }

    private List<String> readOptions(String options) {
        try {
            return this.objectMapper.readValue(options, OPTIONS);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("Stored flashcard options are not valid JSON.", exception);
        }
    }
}
