package com.studyapp.backend.api;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;
import java.util.List;

public final class ApiModels {

    public static final int MAX_SUBJECT_LENGTH = 120;
    public static final int MAX_DESCRIPTION_LENGTH = 2_000;
    public static final int MAX_STUDY_MINUTES = 1_440;

    private ApiModels() {
    }

    public record StudyRequest(
            @NotNull LocalDate date,
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) String subject,
            @Size(max = MAX_DESCRIPTION_LENGTH) String description,
            @Min(1) @Max(MAX_STUDY_MINUTES) int durationMinutes,
            @Min(1) int sessionCount
    ) {}

    public record StudyEntryResponse(
            String id, LocalDate date, String subject, String description,
            int durationMinutes, int sessionCount
    ) {}

    public record ScheduledStudyRequest(
            @NotNull LocalDate date,
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) String subject,
            @Min(1) int sessionCount,
            @Min(1) @Max(MAX_STUDY_MINUTES) int studyMinutes,
            @Min(1) @Max(MAX_STUDY_MINUTES) int breakMinutes
    ) {}

    public record ScheduledStudyResponse(
            String id, LocalDate date, String subject, int sessionCount,
            int studyMinutes, int breakMinutes
    ) {}

    public record ReviewScheduleResponse(
            String id, String subject, LocalDate dueDate, int intervalIndex
    ) {}

    public record RescheduleReviewRequest(@NotNull LocalDate dueDate) {}

    public record FlashcardGenerationRequest(
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) String subject,
            @NotNull @Size(max = 100) List<@NotBlank @Size(max = MAX_DESCRIPTION_LENGTH) String> studySummaries
    ) {}

    public record Flashcard(String question, String answer) {}

    public record FlashcardReviewRequest(@NotNull ReviewDifficulty difficulty) {}

    public enum ReviewDifficulty {
        AGAIN, HARD, EASY
    }

    public record StudyProgressSummary(
            int streakDays, int monthlyStudyHours, int subjectCount
    ) {}
}
