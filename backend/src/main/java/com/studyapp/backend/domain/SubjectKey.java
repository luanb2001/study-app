package com.studyapp.backend.domain;

import java.util.Locale;

public final class SubjectKey {
    private SubjectKey() {
    }

    public static String of(String subject) {
        return subject.trim().toLowerCase(Locale.ROOT);
    }
}
