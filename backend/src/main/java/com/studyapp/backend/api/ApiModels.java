package com.studyapp.backend.api;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

public final class ApiModels {

    public static final int MAX_GENERATED_FLASHCARDS = 20;
    // Installed apps that do not send a count reject more than three cards.
    public static final int DEFAULT_GENERATED_FLASHCARDS = 3;
    public static final int MAX_SUBJECT_LENGTH = 120;
    public static final int MAX_DESCRIPTION_LENGTH = 2_000;
    public static final int MAX_STUDY_MINUTES = 1_440;
    public static final int MAX_NOTION_PAGES = 5;
    private static final String UUID_PATTERN =
            "(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}";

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
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) @Pattern(regexp = "[^\\x00]*") String subject,
            @JsonDeserialize(contentUsing = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotNull @Size(max = 100) List<
                    @Pattern(regexp = "[^\\x00]*") @NotBlank @Size(max = MAX_DESCRIPTION_LENGTH) String> studySummaries,
            @Min(1) @Max(MAX_GENERATED_FLASHCARDS) Integer cardCount,
            @Size(max = 40) List<
                    @NotBlank @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String> previousQuestions
    ) {
        public FlashcardGenerationRequest {
            cardCount = cardCount == null ? DEFAULT_GENERATED_FLASHCARDS : cardCount;
            previousQuestions = previousQuestions == null ? List.of() : previousQuestions;
        }

        public static final class StrictTextDeserializer extends JsonDeserializer<String> {
            @Override
            public String deserialize(JsonParser parser, DeserializationContext context) throws IOException {

                if (!parser.hasToken(JsonToken.VALUE_STRING)) {
                    return context.reportInputMismatch(String.class, "Informe um texto JSON.");
                }

                return parser.getText();
            }
        }
    }

    public record FlashcardStudiesGenerationRequest(
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) @Pattern(regexp = "[^\\x00]*") String subject,
            @NotEmpty @Size(max = 100) List<@NotNull @Valid FlashcardStudyMetadata> studies,
            @Pattern(regexp = UUID_PATTERN) String notionConnectionId,
            @Size(max = MAX_NOTION_PAGES) List<
                    @NotBlank @Pattern(regexp = UUID_PATTERN) String> notionPageIds,
            @Min(1) @Max(MAX_GENERATED_FLASHCARDS) Integer cardCount,
            @Size(max = 40) List<
                    @NotBlank @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String> previousQuestions
    ) {
        public FlashcardStudiesGenerationRequest {
            cardCount = cardCount == null ? DEFAULT_GENERATED_FLASHCARDS : cardCount;
            previousQuestions = previousQuestions == null ? List.of() : previousQuestions;
            notionPageIds = notionPageIds == null ? List.of() : notionPageIds;
        }
    }

    public record FlashcardStudyMetadata(
            @NotNull LocalDate date,
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = MAX_DESCRIPTION_LENGTH) @Pattern(regexp = "[^\\x00]*") String description,
            @Min(1) @Max(MAX_STUDY_MINUTES) int durationMinutes,
            @Min(1) int sessionCount
    ) {}

    public record NotionPageSearchRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN) String connectionId,
            @Size(max = MAX_SUBJECT_LENGTH) String query
    ) {
        public NotionPageSearchRequest {
            query = query == null ? "" : query.strip();
        }
    }

    public record NotionPagesPreviewRequest(
            @NotBlank @Pattern(regexp = UUID_PATTERN) String connectionId,
            @NotEmpty @Size(max = MAX_NOTION_PAGES) List<
                    @NotBlank @Pattern(regexp = UUID_PATTERN) String> pageIds
    ) {}

    public record NotionPageSummary(String pageId, String title, String url, String lastEditedTime) {}

    public record NotionPagePreview(String pageId, String title, String url, String content, boolean truncated) {}

    public record NotionSource(String title, String content) {}

    public record NotionAuthorizationResponse(String authorizationUrl, String state) {}

    public record NotionAuthorizationStatusResponse(String status, String connectionId) {}

    public record NotionConnectionResponse(String id, String workspaceName, String ownerName, String ownerEmail) {}

    public record Flashcard(String question, String answer) {}

    public record SaveFlashcardRequest(
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) @Pattern(regexp = "[^\\x00]*") String subject,
            @NotBlank @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String question,
            @NotBlank @Size(max = 2_000) @Pattern(regexp = "[^\\x00]*") String answer
    ) {}

    public record FlashcardReviewRequest(@NotNull ReviewDifficulty difficulty) {}

    public enum ReviewDifficulty {
        AGAIN, HARD, EASY
    }

    public record StudyProgressSummary(
            int streakDays, int monthlyStudyHours, int subjectCount
    ) {}
}
