package com.studyapp.backend.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.UUID;

/** [shortAnswer] stands for a long [answer] among the choices; the full answer is shown after choosing. */
public record StoredFlashcard(UUID id, String subject, String question, String answer,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> wrongOptions,
        @JsonInclude(JsonInclude.Include.NON_NULL) String shortAnswer) {
    public StoredFlashcard {
        subject = subject.strip();
        question = question.strip();
        answer = answer.strip();
        wrongOptions = wrongOptions == null ? List.of() : wrongOptions.stream().map(String::strip).toList();
        shortAnswer = shortAnswer == null || shortAnswer.isBlank() ? null : shortAnswer.strip();
    }

    public StoredFlashcard(UUID id, String subject, String question, String answer, List<String> wrongOptions) {
        this(id, subject, question, answer, wrongOptions, null);
    }

    public StoredFlashcard(UUID id, String subject, String question, String answer) {
        this(id, subject, question, answer, List.of());
    }
}
