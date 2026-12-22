package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.Flashcard;
import com.studyapp.backend.api.ApiModels.FlashcardGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardStudiesGenerationRequest;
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
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import static com.studyapp.backend.api.ApiModels.WRONG_OPTION_COUNT;

@Service
public class GeminiFlashcardGenerator {
    private static final URI ENDPOINT = URI.create("https://generativelanguage.googleapis.com/v1beta/models/"
            + "gemini-3.1-flash-lite:generateContent");
    private static final Map<String, Object> CARD_SCHEMA = Map.of("type", "object", "properties", Map.of(
            "question", Map.of("type", "string"), "answer", Map.of("type", "string"),
            "wrongOptions", Map.of("type", "array", "items", Map.of("type", "string"),
                    "minItems", WRONG_OPTION_COUNT, "maxItems", WRONG_OPTION_COUNT)),
            "required", List.of("question", "answer", "wrongOptions"), "additionalProperties", false);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final GeminiFlashcardResponse geminiFlashcardResponse;
    private final FlashcardGenerationQuota flashcardGenerationQuota;
    private final String prompt;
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
        this.prompt = new ClassPathResource("prompts/flashcards-v2.txt").getContentAsString(StandardCharsets.UTF_8);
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

        int length = request.studies().stream()
                .mapToInt(study -> study.description().length())
                .sum() + notionSources.stream()
                        .mapToInt(source -> source.title().length() + source.content().length())
                        .sum();

        Map<String, Object> studyMaterial = Map.of(
                "subject", request.subject(),
                "studies", request.studies(),
                "notionSources", notionSources,
                "cardCount", request.cardCount(),
                "previousQuestions", request.previousQuestions());

        return this.generate(accountId, request.subject(), studyMaterial, length, 20_000,
                request.cardCount(), request.previousQuestions());
    }

    private List<Flashcard> generate(String accountId, String subject, Object studyMaterial, int length,
            int maximumLength, int cardCount, List<String> previousQuestions) {

        if (length > maximumLength) {
            throw new IllegalArgumentException("O conteúdo selecionado para geração excede o limite permitido.");
        }

        if (this.apiKey.isBlank()) {
            throw new FlashcardGenerationException(Reason.UNAVAILABLE, "Geração pelo Gemini Free desativada.");
        }

        HttpRequest httpRequest = this.request(studyMaterial, cardCount);
        this.flashcardGenerationQuota.reserve(accountId);
        HttpResponse<byte[]> response = this.send(httpRequest);

        if (response.statusCode() == 429) {
            throw this.flashcardGenerationQuota.providerExhausted(response.headers().firstValue("Retry-After").orElse(""));
        }

        if (response.statusCode() != 200) {
            throw new FlashcardGenerationException(Reason.PROVIDER_FAILURE, "Gemini Free indisponível para geração.");
        }

        return this.geminiFlashcardResponse.parse(response.body(), subject, cardCount, previousQuestions);
    }

    private HttpRequest request(Object studyMaterial, int cardCount) {
        try {
            var body = Map.of(
                    "systemInstruction", Map.of("parts", List.of(Map.of("text", this.prompt))),
                    "contents", List.of(Map.of("role", "user", "parts", List.of(
                            Map.of("text", this.objectMapper.writeValueAsString(studyMaterial))))),
                    "generationConfig", Map.of("responseMimeType", "application/json", "responseJsonSchema",
                            Map.of("type", "array", "minItems", 1, "maxItems", cardCount, "items", CARD_SCHEMA),
                            "maxOutputTokens", 8192));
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
