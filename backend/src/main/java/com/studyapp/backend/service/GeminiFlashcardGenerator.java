package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.Flashcard;
import com.studyapp.backend.api.ApiModels.FlashcardGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardMaterialSizeResponse;
import com.studyapp.backend.api.ApiModels.FlashcardPartGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardPartResponse;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshRequest;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshResponse;
import com.studyapp.backend.api.ApiModels.FlashcardStudiesGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardWrongOptionsRequest;
import com.studyapp.backend.api.ApiModels.NotionSource;
import jakarta.annotation.PreDestroy;
import jakarta.validation.Validator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import com.studyapp.backend.service.FlashcardGenerationException.Reason;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static com.studyapp.backend.api.ApiModels.MAX_GENERATED_FLASHCARDS;
import static com.studyapp.backend.api.ApiModels.WRONG_OPTION_COUNT;

@Service
public class GeminiFlashcardGenerator {
    private static final int MAX_NOTION_MATERIAL_CHARACTERS = NotionService.MAX_NOTION_TOTAL_CHARACTERS;
    private static final URI ENDPOINT = URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
            + "gemini-3.1-flash-lite:generateContent");
    private static final Map<String, Object> WRONG_OPTIONS_SCHEMA = Map.of("type", "array",
            "items", Map.of("type", "string"), "minItems", WRONG_OPTION_COUNT, "maxItems", WRONG_OPTION_COUNT);
    // Gemini writes the properties in this order. Naming the kind of answer first keeps the four choices alike.
    private static final Map<String, Object> CARD_SCHEMA = schema(
            "question", "answerKind", "answer", "wrongOptions");
    private static final Map<String, Object> OPTIONS_SCHEMA = schema(
            "question", "answerKind", "shortAnswer", "wrongOptions");
    // With Notion pages, each card also says the number of the page it came from, 0 for the studies.
    private static final Map<String, Object> SOURCED_CARD_SCHEMA = schema(
            "question", "answerKind", "answer", "wrongOptions", "notionSource");
    private static final Map<String, Object> REFRESH_SCHEMA = schema(
            "question", "action", "newQuestion", "answerKind", "answer", "shortAnswer", "wrongOptions");

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final GeminiFlashcardResponse geminiFlashcardResponse;
    private final FlashcardGenerationQuota flashcardGenerationQuota;
    private final String prompt;
    private final String wrongOptionsPrompt;
    private final String refreshPrompt;
    private final String apiKey;
    private final URI endpoint;
    private final Duration timeout;

    @Autowired
    public GeminiFlashcardGenerator(ObjectMapper objectMapper, Validator validator,
            @Value("${studyapp.gemini.free-enabled}") boolean freeEnabled,
            @Value("${studyapp.gemini.api-key}") String apiKey) throws IOException {
        this(objectMapper, validator, freeEnabled ? apiKey : "", ENDPOINT, Duration.ofSeconds(45), Clock.systemUTC());
    }

    GeminiFlashcardGenerator(ObjectMapper objectMapper, Validator validator, String apiKey, URI endpoint,
            Duration timeout, Clock clock) throws IOException {
        this.objectMapper = objectMapper;
        this.geminiFlashcardResponse = new GeminiFlashcardResponse(objectMapper, validator);
        this.flashcardGenerationQuota = new FlashcardGenerationQuota(clock);
        // HttpRequest includes invalid header values in its exceptions. Never expose a malformed secret.
        this.apiKey = apiKey.matches("[!-~]+") ? apiKey : "";
        this.endpoint = endpoint;
        this.timeout = timeout;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
        this.prompt = new ClassPathResource("prompts/flashcards-v5.txt").getContentAsString(StandardCharsets.UTF_8);
        this.wrongOptionsPrompt = new ClassPathResource("prompts/flashcard-wrong-options-v4.txt")
                .getContentAsString(StandardCharsets.UTF_8);
        this.refreshPrompt = new ClassPathResource("prompts/flashcard-refresh-v2.txt")
                .getContentAsString(StandardCharsets.UTF_8);
    }

    private static Map<String, Object> schema(String... names) {
        Map<String, Object> properties = new LinkedHashMap<>();

        for (String name : names) {
            properties.put(name, switch (name) {
                case "wrongOptions" -> WRONG_OPTIONS_SCHEMA;
                case "notionSource" -> Map.of("type", "integer", "minimum", 0);
                case "action" -> Map.of("type", "string", "enum", List.of("KEEP", "UPDATE", "REMOVE"));
                default -> Map.of("type", "string");
            });
        }

        return Map.of("type", "object", "properties", properties,
                "required", List.of(names), "additionalProperties", false);
    }

    public List<Flashcard> generate(String accountId, FlashcardGenerationRequest request) {

        int length = request.studySummaries().stream().mapToInt(String::length).sum();

        return this.generate(accountId, request.subject(), request, length, 8_000,
                request.cardCount(), request.previousQuestions());
    }

    public List<Flashcard> generate(String accountId, FlashcardStudiesGenerationRequest request) {
        return this.generate(accountId, request, List.of());
    }

    public List<Flashcard> generate(String accountId, FlashcardStudiesGenerationRequest request,
            List<NotionSource> notionSources) {
        return this.generate(accountId, accountId, request, notionSources);
    }

    /**
     * One part of a generation made in several calls. With [split], the material is divided into parts and
     * only part [part] is used, with as many questions as it holds; otherwise the whole material is used
     * again, as the second half of a larger count. Each part has its own wait between requests, so the
     * parts of one generation follow each other; all of them count in the daily quota.
     */
    public FlashcardPartResponse generatePart(String accountId, FlashcardPartGenerationRequest partRequest,
            List<NotionSource> notionSources) {
        var request = partRequest.request();
        String quotaKey = partRequest.part() == 1 ? accountId : accountId + "#part" + partRequest.part();

        if (!partRequest.split()) {
            // The first calls already asked for as many questions as one call holds.
            int alreadyAsked = (partRequest.part() - 1) * MAX_GENERATED_FLASHCARDS;
            return new FlashcardPartResponse(
                    this.generate(accountId, quotaKey, request, notionSources, alreadyAsked), partRequest.part(), 1);
        }

        var parts = FlashcardMaterialParts.split(request.studies(), notionSources);

        if (partRequest.part() > parts.size()) {
            throw new IllegalArgumentException("O conteúdo tem só %d partes.".formatted(parts.size()));
        }

        var part = parts.get(partRequest.part() - 1);
        var partOnly = new FlashcardStudiesGenerationRequest(request.subject(), part.studies(), null, List.of(),
                part.cardCount(MAX_GENERATED_FLASHCARDS), request.previousQuestions(), List.of());
        return new FlashcardPartResponse(this.generate(accountId, quotaKey, partOnly, part.notionSources(), 0),
                partRequest.part(), parts.size());
    }

    /** How many questions the material holds and in how many parts "all the content" would be made. */
    public FlashcardMaterialSizeResponse materialSize(FlashcardStudiesGenerationRequest request,
            List<NotionSource> notionSources) {
        return new FlashcardMaterialSizeResponse(
                FlashcardMaterialParts.estimatedCards(request.studies(), notionSources),
                FlashcardMaterialParts.split(request.studies(), notionSources).size());
    }

    private List<Flashcard> generate(String accountId, String quotaKey, FlashcardStudiesGenerationRequest request,
            List<NotionSource> notionSources) {
        return this.generate(accountId, quotaKey, request, notionSources, 0);
    }

    /**
     * Never asks Gemini for more questions than the material holds, so a short page is not stretched into
     * repeated or trivial questions. When the earlier calls already used it all, Gemini is not called.
     */
    private List<Flashcard> generate(String accountId, String quotaKey, FlashcardStudiesGenerationRequest asked,
            List<NotionSource> notionSources, int alreadyAsked) {
        int holds = FlashcardMaterialParts.estimatedCards(asked.studies(), notionSources) - alreadyAsked;

        if (holds <= 0) {
            return List.of();
        }

        var request = new FlashcardStudiesGenerationRequest(asked.subject(), asked.studies(),
                asked.notionConnectionId(), asked.notionPageIds(), Math.min(asked.cardCount(), holds),
                asked.previousQuestions(), asked.notionPages());

        int length = request.studies().stream()
                .mapToInt(study -> study.description().length())
                .sum() + notionSources.stream()
                        .mapToInt(source -> source.title().length() + source.content().length())
                        .sum();

        Map<String, Object> studyMaterial = Map.of(
                "subject", request.subject(),
                "studies", request.studies(),
                "notionSources", this.numberedSources(notionSources),
                "cardCount", request.cardCount(),
                "previousQuestions", request.previousQuestions());

        return this.generate(accountId, quotaKey, request.subject(), studyMaterial, length, 20_000,
                request.cardCount(), request.previousQuestions(), notionSources);
    }

    /** Numbered from 1, so Gemini can say where a card came from without seeing page IDs. */
    private List<Map<String, Object>> numberedSources(List<NotionSource> notionSources) {
        List<Map<String, Object>> numbered = new ArrayList<>();

        for (int index = 0; index < notionSources.size(); index++) {
            NotionSource source = notionSources.get(index);
            numbered.add(Map.of("source", index + 1, "title", source.title(), "content", source.content()));
        }

        return numbered;
    }

    private List<Flashcard> generate(String accountId, String subject, Object studyMaterial, int length,
            int maximumLength, int cardCount, List<String> previousQuestions) {
        return this.generate(accountId, subject, studyMaterial, length, maximumLength, cardCount,
                previousQuestions, List.of());
    }

    private List<Flashcard> generate(String accountId, String subject, Object studyMaterial, int length,
            int maximumLength, int cardCount, List<String> previousQuestions, List<NotionSource> notionSources) {
        return this.generate(accountId, accountId, subject, studyMaterial, length, maximumLength, cardCount,
                previousQuestions, notionSources);
    }

    private List<Flashcard> generate(String accountId, String quotaKey, String subject, Object studyMaterial,
            int length, int maximumLength, int cardCount, List<String> previousQuestions,
            List<NotionSource> notionSources) {

        var items = notionSources.isEmpty() ? CARD_SCHEMA : SOURCED_CARD_SCHEMA;
        String localizedPrompt = this.prompt.replace("{language}", RequestLanguage.current().nameInPrompt());
        byte[] body = this.call(accountId, quotaKey, localizedPrompt, studyMaterial, length, maximumLength,
                Map.of("type", "array", "minItems", 1, "maxItems", cardCount, "items", items));

        return this.geminiFlashcardResponse.parse(body, subject, cardCount, previousQuestions, notionSources);
    }

    /** Generations the server can still make today, shown before a choice that uses several. */
    public int remainingGenerations() {
        return this.flashcardGenerationQuota.remaining();
    }

    /**
     * Checks cards made from one page against its current text: each one is kept, corrected or removed.
     * Nothing is saved here; the person confirms the result in the app. A card whose answer did not come
     * back properly is left out, and stays as it was.
     */
    public FlashcardRefreshResponse refresh(String accountId, FlashcardRefreshRequest request, NotionSource page) {

        int length = page.title().length() + page.content().length() + request.cards().stream()
                .mapToInt(card -> card.question().length() + card.answer().length()).sum();
        List<Map<String, String>> cards = request.cards().stream()
                .map(card -> Map.of("question", card.question(), "answer", card.answer()))
                .toList();
        Map<String, Object> material = Map.of(
                "subject", request.subject(),
                "page", Map.of("title", page.title(), "content", page.content()),
                "cards", cards);
        int count = request.cards().size();
        // Its own wait between requests, so refreshing cards does not hold back a generation.
        byte[] body = this.call(accountId, accountId + "#refresh", this.refreshPrompt, material, length,
                20_000 + MAX_NOTION_MATERIAL_CHARACTERS,
                Map.of("type", "array", "minItems", count, "maxItems", count, "items", REFRESH_SCHEMA));

        return new FlashcardRefreshResponse(page.lastEditedTime(),
                this.geminiFlashcardResponse.parseRefresh(body, request));
    }

    /**
     * Writes three wrong options for saved cards that have none. A card whose options Gemini did not write
     * properly comes back without them, so the review keeps revealing its answer.
     */
    public List<Flashcard> completeWrongOptions(String accountId, FlashcardWrongOptionsRequest request) {
        return this.completeWrongOptions(accountId, request, List.of());
    }

    /** [notionSources] come from the subject's linked pages and have their own limit of characters. */
    public List<Flashcard> completeWrongOptions(String accountId, FlashcardWrongOptionsRequest request,
            List<NotionSource> notionSources) {

        int notionLength = notionSources.stream()
                .mapToInt(source -> source.title().length() + source.content().length())
                .sum();
        int length = request.studies().stream().mapToInt(study -> study.description().length()).sum()
                + request.cards().stream().mapToInt(card -> card.question().length() + card.answer().length()).sum()
                + notionLength;

        Map<String, Object> studyMaterial = Map.of(
                "subject", request.subject(),
                "cards", request.cards(),
                "studies", request.studies(),
                "notionSources", notionSources);
        int count = request.cards().size();
        // Its own wait between requests: the review asks for these right after generating new cards.
        byte[] body = this.call(accountId, accountId + "#wrong-options", this.wrongOptionsPrompt, studyMaterial,
                length, 20_000 + MAX_NOTION_MATERIAL_CHARACTERS,
                Map.of("type", "array", "minItems", count, "maxItems", count, "items", OPTIONS_SCHEMA));

        return this.geminiFlashcardResponse.parseWrongOptions(body, request);
    }

    private byte[] call(String accountId, String quotaKey, String prompt, Object studyMaterial, int length,
            int maximumLength, Map<String, Object> responseSchema) {

        if (length > maximumLength) {
            throw new IllegalArgumentException("O conteúdo selecionado para geração excede o limite permitido.");
        }

        if (this.apiKey.isBlank()) {
            throw new FlashcardGenerationException(Reason.UNAVAILABLE, "Geração pelo Gemini Free desativada.");
        }

        HttpRequest httpRequest = this.request(prompt, studyMaterial, responseSchema);
        this.flashcardGenerationQuota.reserve(quotaKey);
        HttpResponse<byte[]> response = this.send(httpRequest);

        if (response.statusCode() == 429) {
            throw this.flashcardGenerationQuota.providerExhausted(response.headers().firstValue("Retry-After").orElse(""));
        }

        if (response.statusCode() != 200) {
            throw new FlashcardGenerationException(Reason.PROVIDER_FAILURE, "Gemini Free indisponível para geração.");
        }

        return response.body();
    }

    private HttpRequest request(String prompt, Object studyMaterial, Map<String, Object> responseSchema) {
        try {
            var body = Map.of(
                    "systemInstruction", Map.of("parts", List.of(Map.of("text", prompt))),
                    "contents", List.of(Map.of("role", "user", "parts", List.of(
                            Map.of("text", this.objectMapper.writeValueAsString(studyMaterial))))),
                    "generationConfig", Map.of("responseMimeType", "application/json",
                            "responseJsonSchema", responseSchema, "maxOutputTokens", 8192));
            return HttpRequest.newBuilder(this.endpoint)
                    .header("Content-Type", "application/json")
                    .header("x-goog-api-key", this.apiKey)
                    .POST(HttpRequest.BodyPublishers.ofByteArray(this.objectMapper.writeValueAsBytes(body))).build();
        } catch (IOException exception) {
            throw new IllegalStateException("Falha ao preparar o pedido de geração.");
        }
    }

    private HttpResponse<byte[]> send(HttpRequest request) {
        var pending = this.httpClient.sendAsync(request, info -> info.statusCode() == 200
                ? HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), 65_536).apply(info)
                : HttpResponse.BodySubscribers.replacing(new byte[0]));

        try {
            return pending.get(this.timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            pending.cancel(true);
            throw this.timeoutError();
        } catch (InterruptedException exception) {
            pending.cancel(true);
            Thread.currentThread().interrupt();
            throw new FlashcardGenerationException(Reason.UNAVAILABLE, "Geração interrompida.");
        } catch (ExecutionException exception) {

            if (exception.getCause() instanceof HttpTimeoutException) {
                throw this.timeoutError();
            }

            throw new FlashcardGenerationException(Reason.PROVIDER_FAILURE, "Falha ao receber a resposta do Gemini Free.");
        }
    }

    private FlashcardGenerationException timeoutError() {
        return new FlashcardGenerationException(Reason.TIMEOUT, "O Gemini Free excedeu o tempo de geração.");
    }

    @PreDestroy
    void close() {
        this.httpClient.shutdownNow();
    }
}
