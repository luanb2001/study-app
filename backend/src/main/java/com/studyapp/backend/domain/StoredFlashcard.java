package com.studyapp.backend.domain;

import java.util.UUID;

public record StoredFlashcard(UUID id, String subject, String question, String answer) {
    public StoredFlashcard {
        subject = subject.strip();
        question = question.strip();
        answer = answer.strip();
    }
}
