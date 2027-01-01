package com.studyapp.backend.api;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.io.IOException;
import java.time.Instant;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

public final class ApiModels {

    public static final int MAX_GENERATED_FLASHCARDS = 20;
    // Installed apps that do not send a count reject more than three cards.
    public static final int DEFAULT_GENERATED_FLASHCARDS = 3;
    public static final int MAX_SUBJECT_LENGTH = 120;
    public static final int MAX_DESCRIPTION_LENGTH = 2_000;
    public static final int MAX_STUDY_MINUTES = 1_440;
    public static final int MAX_NOTION_PAGES = 5;
    public static final int MAX_NOTION_PAGE_TITLE_LENGTH = 200;
    public static final int WRONG_OPTION_COUNT = 3;
    public static final int MAX_OPTION_LENGTH = 300;
    public static final int MAX_EXPLANATION_LENGTH = 300;
    public static final int MAX_STATUS_PAGES = 20;
    public static final int MAX_GENERATION_PARTS = 3;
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
            @NotNull @Size(max = 100) List<@NotNull @Valid FlashcardStudyMetadata> studies,
            @Pattern(regexp = UUID_PATTERN) String notionConnectionId,
            @Size(max = MAX_NOTION_PAGES) List<
                    @NotBlank @Pattern(regexp = UUID_PATTERN) String> notionPageIds,
            @Min(1) @Max(MAX_GENERATED_FLASHCARDS) Integer cardCount,
            @Size(max = 40) List<
                    @NotBlank @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String> previousQuestions,
            @Size(max = MAX_NOTION_PAGES) List<@NotNull @Valid NotionPageReference> notionPages
    ) {
        public FlashcardStudiesGenerationRequest {
            cardCount = cardCount == null ? DEFAULT_GENERATED_FLASHCARDS : cardCount;
            previousQuestions = previousQuestions == null ? List.of() : previousQuestions;
            notionPageIds = notionPageIds == null ? List.of() : notionPageIds;
            notionPages = notionPages == null ? List.of() : notionPages;
        }

        public FlashcardStudiesGenerationRequest(String subject, List<FlashcardStudyMetadata> studies,
                String notionConnectionId, List<String> notionPageIds, Integer cardCount,
                List<String> previousQuestions) {
            this(subject, studies, notionConnectionId, notionPageIds, cardCount, previousQuestions, List.of());
        }

        @JsonIgnore
        public List<NotionPageReference> allNotionPages() {

            if (this.notionConnectionId == null) {
                return this.notionPages;
            }

            var pages = new java.util.ArrayList<>(this.notionPages);
            this.notionPageIds.forEach(pageId -> pages.add(new NotionPageReference(this.notionConnectionId, pageId)));
            return List.copyOf(pages);
        }

        @JsonIgnore
        @AssertTrue(message = "Informe estudos com descrição ou páginas do Notion.")
        public boolean isMaterialPresent() {
            return this.studies == null || !this.studies.isEmpty() || !this.allNotionPages().isEmpty();
        }

        @JsonIgnore
        @AssertTrue(message = "No máximo 5 páginas do Notion.")
        public boolean isNotionPageCountValid() {
            return this.allNotionPages().size() <= MAX_NOTION_PAGES;
        }
    }

    public record NotionPageReference(
            @NotBlank @Pattern(regexp = UUID_PATTERN) String connectionId,
            @NotBlank @Pattern(regexp = UUID_PATTERN) String pageId
    ) {}

    public record SubjectNotionSourceRequest(
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) @Pattern(regexp = "[^\\x00]*") String subject,
            @NotBlank @Pattern(regexp = UUID_PATTERN) String connectionId,
            @NotBlank @Pattern(regexp = UUID_PATTERN) String pageId,
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotNull @Size(max = MAX_NOTION_PAGE_TITLE_LENGTH) @Pattern(regexp = "[^\\x00]*") String pageTitle
    ) {}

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

    public record NotionPagePreview(String pageId, String title, String url, String content, boolean truncated,
            @JsonInclude(JsonInclude.Include.NON_NULL) Instant lastEditedTime) {
        public NotionPagePreview(String pageId, String title, String url, String content, boolean truncated) {
            this(pageId, title, url, content, truncated, null);
        }
    }

    /** Gemini receives only the title and content, never page IDs or links. */
    public record NotionSource(String title, String content,
            @JsonIgnore String pageId, @JsonIgnore Instant lastEditedTime) {
        public NotionSource(String title, String content) {
            this(title, content, null, null);
        }
    }

    public record NotionPagesStatusRequest(
            @NotEmpty @Size(max = MAX_STATUS_PAGES) List<@NotNull @Valid NotionPageReference> pages
    ) {}

    public record NotionPageStatus(String connectionId, String pageId, boolean available,
            @JsonInclude(JsonInclude.Include.NON_NULL) Instant lastEditedTime) {}

    public record NotionAuthorizationResponse(String authorizationUrl, String state) {}

    public record NotionAuthorizationStatusResponse(String status, String connectionId) {}

    public record NotionConnectionResponse(String id, String workspaceName, String ownerName, String ownerEmail) {}

    public record Flashcard(String question, String answer,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> wrongOptions,
            @JsonInclude(JsonInclude.Include.NON_NULL) String shortAnswer,
            @JsonInclude(JsonInclude.Include.NON_NULL) String sourcePageId,
            @JsonInclude(JsonInclude.Include.NON_NULL) Instant sourceEditedAt,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> explanations) {
        public Flashcard {
            wrongOptions = wrongOptions == null ? List.of() : List.copyOf(wrongOptions);
            explanations = explanations == null ? List.of() : List.copyOf(explanations);
        }

        public Flashcard(String question, String answer, List<String> wrongOptions, String shortAnswer) {
            this(question, answer, wrongOptions, shortAnswer, null, null, List.of());
        }

        public Flashcard(String question, String answer, List<String> wrongOptions) {
            this(question, answer, wrongOptions, null);
        }

        public Flashcard(String question, String answer) {
            this(question, answer, List.of());
        }
    }

    /**
     * Optional fields stay out of the JSON so older cards keep the payload already stored for them.
     * The explanations are why the answer is right, then why each wrong option is wrong, in their order.
     */
    public record SaveFlashcardRequest(
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) @Pattern(regexp = "[^\\x00]*") String subject,
            @NotBlank @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String question,
            @NotBlank @Size(max = 2_000) @Pattern(regexp = "[^\\x00]*") String answer,
            @JsonInclude(JsonInclude.Include.NON_EMPTY)
            @JsonDeserialize(contentUsing = FlashcardGenerationRequest.StrictTextDeserializer.class)
            List<@NotBlank @Size(max = MAX_OPTION_LENGTH) @Pattern(regexp = "[^\\x00]*") String> wrongOptions,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @Size(max = MAX_OPTION_LENGTH) @Pattern(regexp = "[^\\x00]*") String shortAnswer,
            @JsonInclude(JsonInclude.Include.NON_NULL)
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @Pattern(regexp = UUID_PATTERN) String sourcePageId,
            @JsonInclude(JsonInclude.Include.NON_NULL) Instant sourceEditedAt,
            @JsonInclude(JsonInclude.Include.NON_EMPTY)
            @JsonDeserialize(contentUsing = FlashcardGenerationRequest.StrictTextDeserializer.class)
            List<@NotBlank @Size(max = MAX_EXPLANATION_LENGTH) @Pattern(regexp = "[^\\x00]*") String> explanations
    ) {
        public SaveFlashcardRequest {
            wrongOptions = wrongOptions == null ? List.of() : wrongOptions;
            explanations = explanations == null ? List.of() : explanations;
        }

        public SaveFlashcardRequest(String subject, String question, String answer, List<String> wrongOptions,
                String shortAnswer) {
            this(subject, question, answer, wrongOptions, shortAnswer, null, null, List.of());
        }

        public SaveFlashcardRequest(String subject, String question, String answer, List<String> wrongOptions) {
            this(subject, question, answer, wrongOptions, null);
        }

        public SaveFlashcardRequest(String subject, String question, String answer) {
            this(subject, question, answer, List.of());
        }

        @JsonIgnore
        @AssertTrue(message = "Informe a página de origem junto da data da última edição.")
        public boolean isSourceValid() {
            return (this.sourcePageId == null) == (this.sourceEditedAt == null);
        }

        @JsonIgnore
        @AssertTrue(message = "Informe nenhuma explicação ou uma para cada alternativa.")
        public boolean isExplanationsValid() {
            return this.explanations.isEmpty() || (this.wrongOptions.size() == WRONG_OPTION_COUNT
                    && this.explanations.size() == WRONG_OPTION_COUNT + 1
                    && this.explanations.stream().noneMatch(Objects::isNull));
        }

        @JsonIgnore
        @AssertTrue(message = "Informe um resumo da resposta com texto.")
        public boolean isShortAnswerValid() {
            return this.shortAnswer == null || !this.shortAnswer.isBlank();
        }

        @JsonIgnore
        @AssertTrue(message = "Informe nenhuma ou três alternativas erradas, diferentes entre si e da resposta.")
        public boolean isWrongOptionsValid() {

            if (this.wrongOptions.isEmpty()) {
                return true;
            }

            if (this.wrongOptions.size() != WRONG_OPTION_COUNT || this.answer == null
                    || this.wrongOptions.stream().anyMatch(Objects::isNull)) {
                return false;
            }

            Set<String> choices = new HashSet<>();
            choices.add(this.answer.strip().toLowerCase(Locale.ROOT));

            // The short answer is the right choice on screen, so no wrong option may repeat it either.
            if (this.shortAnswer != null) {
                choices.add(this.shortAnswer.strip().toLowerCase(Locale.ROOT));
            }

            for (String option : this.wrongOptions) {

                if (!choices.add(option.strip().toLowerCase(Locale.ROOT))) {
                    return false;
                }

            }

            return true;
        }
    }

    public record FlashcardWrongOptionsRequest(
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) @Pattern(regexp = "[^\\x00]*") String subject,
            @NotEmpty @Size(max = MAX_GENERATED_FLASHCARDS) List<@NotNull @Valid FlashcardWithoutOptions> cards,
            @Size(max = 100) List<@NotNull @Valid FlashcardStudyMetadata> studies,
            @Size(max = MAX_NOTION_PAGES) List<@NotNull @Valid NotionPageReference> notionPages
    ) {
        public FlashcardWrongOptionsRequest {
            studies = studies == null ? List.of() : studies;
            notionPages = notionPages == null ? List.of() : notionPages;
        }

        public FlashcardWrongOptionsRequest(String subject, List<FlashcardWithoutOptions> cards,
                List<FlashcardStudyMetadata> studies) {
            this(subject, cards, studies, List.of());
        }
    }

    public record FlashcardWithoutOptions(
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String question,
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = 2_000) @Pattern(regexp = "[^\\x00]*") String answer
    ) {}

    public record FlashcardPartGenerationRequest(
            @NotNull @Valid FlashcardStudiesGenerationRequest request,
            @Min(1) @Max(MAX_GENERATION_PARTS) int part,
            boolean split
    ) {}

    public record FlashcardPartResponse(List<Flashcard> cards, int part, int partCount) {}

    public record FlashcardMaterialSizeResponse(int estimatedCards, int partCount) {}

    public record FlashcardGenerationQuotaResponse(int remaining, int dailyLimit) {}

    public record FlashcardRefreshRequest(
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = MAX_SUBJECT_LENGTH) @Pattern(regexp = "[^\\x00]*") String subject,
            @NotNull @Valid NotionPageReference page,
            @NotEmpty @Size(max = MAX_GENERATED_FLASHCARDS) List<@NotNull @Valid FlashcardToRefresh> cards
    ) {
        @JsonIgnore
        @AssertTrue(message = "Envie cada cartão uma única vez.")
        public boolean isEachCardOnce() {
            return this.cards == null || this.cards.stream().map(FlashcardToRefresh::id)
                    .filter(Objects::nonNull).map(id -> id.toLowerCase(Locale.ROOT)).distinct().count()
                    == this.cards.size();
        }
    }

    public record FlashcardToRefresh(
            @NotBlank @Pattern(regexp = UUID_PATTERN) String id,
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String question,
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = 2_000) @Pattern(regexp = "[^\\x00]*") String answer
    ) {}

    public record FlashcardRefreshResponse(Instant pageEditedAt, List<FlashcardRefreshResult> cards) {}

    public record FlashcardRefreshResult(String id, FlashcardRefreshAction action,
            @JsonInclude(JsonInclude.Include.NON_NULL) String question,
            @JsonInclude(JsonInclude.Include.NON_NULL) String answer,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> wrongOptions,
            @JsonInclude(JsonInclude.Include.NON_NULL) String shortAnswer,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> explanations) {}

    public enum FlashcardRefreshAction {
        KEEP, UPDATE, REMOVE
    }

    public record FlashcardReviewRequest(@NotNull ReviewDifficulty difficulty) {}

    public enum ReviewDifficulty {
        AGAIN, HARD, EASY
    }

    public record StudyProgressSummary(
            int streakDays, int monthlyStudyHours, int subjectCount
    ) {}
}
