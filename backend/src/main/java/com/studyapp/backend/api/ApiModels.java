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

        /** The pages of one account, as older apps send them, or of several accounts. */
        @JsonIgnore
        public List<NotionPageReference> allNotionPages() {

            if (this.notionConnectionId == null) {
                return this.notionPages;
            }

            var pages = new java.util.ArrayList<>(this.notionPages);
            this.notionPageIds.forEach(pageId -> pages.add(new NotionPageReference(this.notionConnectionId, pageId)));
            return List.copyOf(pages);
        }

        /** Studies with descriptions, linked Notion pages, or both. */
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

    /** A Notion page and the connected account that can read it. */
    public record NotionPageReference(
            @NotBlank @Pattern(regexp = UUID_PATTERN) String connectionId,
            @NotBlank @Pattern(regexp = UUID_PATTERN) String pageId
    ) {}

    /** A page linked to a subject. The title is kept for showing the link without opening Notion. */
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

    /**
     * Text of a page as Gemini reads it. The page and its last edit stay on the server: Gemini gets no IDs or
     * links, only the number of the source, and answers with that number.
     */
    public record NotionSource(String title, String content,
            @JsonIgnore String pageId, @JsonIgnore Instant lastEditedTime) {
        public NotionSource(String title, String content) {
            this(title, content, null, null);
        }
    }

    /** Pages whose last edit the app wants to know, to see whether cards made from them are outdated. */
    public record NotionPagesStatusRequest(
            @NotEmpty @Size(max = MAX_STATUS_PAGES) List<@NotNull @Valid NotionPageReference> pages
    ) {}

    /** [available] is false when the page was removed, its access was taken back or its account is gone. */
    public record NotionPageStatus(String connectionId, String pageId, boolean available,
            @JsonInclude(JsonInclude.Include.NON_NULL) Instant lastEditedTime) {}

    public record NotionAuthorizationResponse(String authorizationUrl, String state) {}

    public record NotionAuthorizationStatusResponse(String status, String connectionId) {}

    public record NotionConnectionResponse(String id, String workspaceName, String ownerName, String ownerEmail) {}

    /**
     * [wrongOptions] holds the three wrong choices of a multiple-choice question, or none. [shortAnswer] is the
     * right choice when [answer] is too long to be one.
     */
    /** A generated card; one made from a Notion page says which page and when it had last been edited. */
    public record Flashcard(String question, String answer,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> wrongOptions,
            @JsonInclude(JsonInclude.Include.NON_NULL) String shortAnswer,
            @JsonInclude(JsonInclude.Include.NON_NULL) String sourcePageId,
            @JsonInclude(JsonInclude.Include.NON_NULL) Instant sourceEditedAt) {
        public Flashcard {
            wrongOptions = wrongOptions == null ? List.of() : List.copyOf(wrongOptions);
        }

        public Flashcard(String question, String answer, List<String> wrongOptions, String shortAnswer) {
            this(question, answer, wrongOptions, shortAnswer, null, null);
        }

        public Flashcard(String question, String answer, List<String> wrongOptions) {
            this(question, answer, wrongOptions, null);
        }

        public Flashcard(String question, String answer) {
            this(question, answer, List.of());
        }
    }

    /** Cards saved before multiple choice have no wrong options; their payload keeps the old shape. */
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
            @JsonInclude(JsonInclude.Include.NON_NULL) Instant sourceEditedAt
    ) {
        public SaveFlashcardRequest {
            wrongOptions = wrongOptions == null ? List.of() : wrongOptions;
        }

        public SaveFlashcardRequest(String subject, String question, String answer, List<String> wrongOptions,
                String shortAnswer) {
            this(subject, question, answer, wrongOptions, shortAnswer, null, null);
        }

        public SaveFlashcardRequest(String subject, String question, String answer, List<String> wrongOptions) {
            this(subject, question, answer, wrongOptions, null);
        }

        public SaveFlashcardRequest(String subject, String question, String answer) {
            this(subject, question, answer, List.of());
        }

        /** The page of a generated card comes with the time of its last edit, or neither comes. */
        @JsonIgnore
        @AssertTrue(message = "Informe a página de origem junto da data da última edição.")
        public boolean isSourceValid() {
            return (this.sourcePageId == null) == (this.sourceEditedAt == null);
        }

        /** Absent, or a real text: a blank one would be an empty choice. */
        @JsonIgnore
        @AssertTrue(message = "Informe um resumo da resposta com texto.")
        public boolean isShortAnswerValid() {
            return this.shortAnswer == null || !this.shortAnswer.isBlank();
        }

        /** None, or three different choices that also differ from the right answer. */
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

    /** Saved cards that still have no wrong options, and the studies that explain them. */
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

    /** A saved card; an answer longer than an option also gets a short version to stand among the choices. */
    public record FlashcardWithoutOptions(
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = 500) @Pattern(regexp = "[^\\x00]*") String question,
            @JsonDeserialize(using = FlashcardGenerationRequest.StrictTextDeserializer.class)
            @NotBlank @Size(max = 2_000) @Pattern(regexp = "[^\\x00]*") String answer
    ) {}

    /**
     * One call of a generation made in parts: [part] counts from 1. With [split], the material is divided
     * into parts ("all the content"); without it, the whole material is used again for more questions.
     */
    public record FlashcardPartGenerationRequest(
            @NotNull @Valid FlashcardStudiesGenerationRequest request,
            @Min(1) @Max(MAX_GENERATION_PARTS) int part,
            boolean split
    ) {}

    /** The cards of one part, and how many parts the material has (1 when it was not split). */
    public record FlashcardPartResponse(List<Flashcard> cards, int part, int partCount) {}

    /** About how many questions the material holds, and in how many parts "all the content" is made. */
    public record FlashcardMaterialSizeResponse(int estimatedCards, int partCount) {}

    /** How many generations the server can still make today, out of [dailyLimit]. */
    public record FlashcardGenerationQuotaResponse(int remaining, int dailyLimit) {}

    /** Cards made from one Notion page that changed since, to be checked against its current text. */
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

    /** What to do with each card; a card missing here could not be checked and stays as it was. */
    public record FlashcardRefreshResponse(Instant pageEditedAt, List<FlashcardRefreshResult> cards) {}

    /** [question], [answer] and the choices are the corrected card, present only when [action] is UPDATE. */
    public record FlashcardRefreshResult(String id, FlashcardRefreshAction action,
            @JsonInclude(JsonInclude.Include.NON_NULL) String question,
            @JsonInclude(JsonInclude.Include.NON_NULL) String answer,
            @JsonInclude(JsonInclude.Include.NON_EMPTY) List<String> wrongOptions,
            @JsonInclude(JsonInclude.Include.NON_NULL) String shortAnswer) {}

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
