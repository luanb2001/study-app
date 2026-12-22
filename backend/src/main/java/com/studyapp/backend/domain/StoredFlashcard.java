package com.studyapp.backend.domain;

import com.fasterxml.jackson.annotation.JsonInclude;

import java.util.List;
import java.util.UUID;

public record StoredFlashcard(UUID id, String subject, String question, String answer,
        @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> wrongOptions) {
    public StoredFlashcard {
        subject = subject.strip();
        question = question.strip();
        answer = answer.strip();
        wrongOptions = wrongOptions == null ? List.of() : wrongOptions.stream().map(String::strip).toList();
    }

    public StoredFlashcard(UUID id, String subject, String question, String answer) {
        this(id, subject, question, answer, List.of());
    }
}
