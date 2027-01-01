package com.studyapp.backend.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record StoredFlashcard(UUID id, String subject, String question, String answer,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> wrongOptions,
        @JsonInclude(JsonInclude.Include.NON_NULL) String shortAnswer,
        @JsonInclude(JsonInclude.Include.NON_NULL) String sourcePageId,
        @JsonInclude(JsonInclude.Include.NON_NULL) Instant sourceEditedAt,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> explanations) {
    public StoredFlashcard {
        subject = subject.strip();
        question = question.strip();
        answer = answer.strip();
        wrongOptions = wrongOptions == null ? List.of() : wrongOptions.stream().map(String::strip).toList();
        explanations = explanations == null ? List.of() : explanations.stream().map(String::strip).toList();
        shortAnswer = shortAnswer == null || shortAnswer.isBlank() ? null : shortAnswer.strip();

        // A source is the page and the time together; half of it could never be checked.
        if (sourcePageId == null || sourceEditedAt == null) {
            sourcePageId = null;
            sourceEditedAt = null;
        } else {
            sourcePageId = UUID.fromString(sourcePageId).toString();
        }

    }

    public StoredFlashcard(UUID id, String subject, String question, String answer, List<String> wrongOptions,
            String shortAnswer) {
        this(id, subject, question, answer, wrongOptions, shortAnswer, null, null, List.of());
    }

    public StoredFlashcard(UUID id, String subject, String question, String answer, List<String> wrongOptions) {
        this(id, subject, question, answer, wrongOptions, null);
    }

    public StoredFlashcard(UUID id, String subject, String question, String answer) {
        this(id, subject, question, answer, List.of());
    }
}
