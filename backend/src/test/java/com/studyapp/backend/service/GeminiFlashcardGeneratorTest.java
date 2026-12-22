package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.studyapp.backend.api.ApiModels.Flashcard;
import com.studyapp.backend.api.ApiModels.FlashcardGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardStudiesGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardStudyMetadata;
import com.studyapp.backend.api.ApiModels.NotionSource;
import com.sun.net.httpserver.HttpExchange;
import com.studyapp.backend.service.FlashcardGenerationException.Reason;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GeminiFlashcardGeneratorTest {
    private static final FlashcardGenerationRequest INPUT = new FlashcardGenerationRequest("Astro de teste",
            List.of("No catálogo fictício, Lumera tem sete luas."), null, null);
    private static final String CARDS = """
            [{"question":" Quantas luas tem Lumera? ","answer":"Sete.","wrongOptions":[" Duas. ","Cinco.","Nove."]}]
            """;
    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());
    private final Clock clock = mock(Clock.class);
    private final Instant start = Instant.parse("2026-12-01T12:00:00Z");
    private final AtomicInteger calls = new AtomicInteger();
    private final AtomicReference<JsonNode> received = new AtomicReference<>();
    private final AtomicReference<String> receivedKey = new AtomicReference<>();
    private HttpServer httpServer;
    private ValidatorFactory validatorFactory;
    private GeminiFlashcardGenerator geminiFlashcardGenerator;

    @BeforeEach
    void setup() throws Exception {
        when(this.clock.instant()).thenReturn(this.start);
        this.httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        this.validatorFactory = Validation.buildDefaultValidatorFactory();
        this.httpServer.start();
    }

    @AfterEach
    void cleanup() {

        if (this.geminiFlashcardGenerator != null) {
            this.geminiFlashcardGenerator.close();
        }

        this.httpServer.stop(0);
        this.validatorFactory.close();
    }

    @Test
    void sendsOnlyStudyMaterialAndSchemaAndBlocksAnOverlappingRequest() throws Exception {
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        byte[] response = this.envelope(CARDS, "STOP");
        this.listen(exchange -> {
            entered.countDown();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
            this.reply(exchange, 200, response);
        }, Duration.ofSeconds(10));

        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var first = executor.submit(() -> this.geminiFlashcardGenerator.generate("conta-A", INPUT));
            try {
                assertThat(entered.await(5, TimeUnit.SECONDS)).isTrue();
                assertThat(this.failure("conta-A", Reason.QUOTA).retryAfterSeconds()).isEqualTo(60L);
            } finally {
                release.countDown();
            }
            assertThat(first.get(5, TimeUnit.SECONDS)).containsExactly(new Flashcard("Quantas luas tem Lumera?", "Sete.",
                    List.of("Duas.", "Cinco.", "Nove.")));
        }

        JsonNode body = this.received.get();
        JsonNode material = this.objectMapper.readTree(body.at("/contents/0/parts/0/text").textValue());
        assertThat(material).isEqualTo(this.objectMapper.valueToTree(INPUT));
        assertThat(body.at("/systemInstruction/parts/0/text").textValue()).contains("flashcards").doesNotContain("Lumera");
        assertThat(body.at("/generationConfig/responseMimeType").textValue()).isEqualTo("application/json");
        assertThat(body.at("/generationConfig/responseJsonSchema/items/required").toString())
                .contains("question", "answer", "wrongOptions");
        assertThat(body.at("/generationConfig/responseJsonSchema/items/properties/wrongOptions/minItems").asInt())
                .isEqualTo(3);
        assertThat(body.at("/generationConfig/responseJsonSchema/items/properties/wrongOptions/maxItems").asInt())
                .isEqualTo(3);
        assertThat(body.toString()).doesNotContain("conta-A", "chave-sintetica");
        assertThat(this.receivedKey.get()).isEqualTo("chave-sintetica");
        assertThat(this.calls.get()).isOne();
    }

    @Test
    void sendsNotionPageTextToGeminiWithoutNotionPageIds() throws Exception {
        this.listen(exchange -> this.reply(exchange, 200, this.envelope(CARDS, "STOP")), Duration.ofSeconds(5));
        String notionPageId = "1bd20df2-cc28-4bee-aef6-5dd9a9f62bb1";
        var request = new FlashcardStudiesGenerationRequest(
                "Álgebra",
                List.of(new FlashcardStudyMetadata(LocalDate.parse("2026-12-16"), "Igualdade entre expressões.", 30, 2)),
                "4b6f3a0e-7a39-4c55-9d0b-5f6f0c1d2e3f",
                List.of(notionPageId), 10, List.of("O que é uma igualdade?"));

        this.geminiFlashcardGenerator.generate("conta-A", request,
                List.of(new NotionSource("Equações", "Uma equação preserva a igualdade.")));

        JsonNode body = this.received.get();
        JsonNode material = this.objectMapper.readTree(body.at("/contents/0/parts/0/text").textValue());
        assertThat(material.path("notionSources").get(0).path("title").asText()).isEqualTo("Equações");
        assertThat(material.path("notionSources").get(0).path("content").asText())
                .isEqualTo("Uma equação preserva a igualdade.");
        assertThat(material.path("cardCount").asInt()).isEqualTo(10);
        assertThat(material.path("previousQuestions").get(0).asText()).isEqualTo("O que é uma igualdade?");
        assertThat(body.at("/generationConfig/responseJsonSchema/maxItems").asInt()).isEqualTo(10);
        assertThat(body.toString()).contains("Uma equação preserva a igualdade.").doesNotContain(notionPageId)
                .doesNotContain("4b6f3a0e-7a39-4c55-9d0b-5f6f0c1d2e3f");
    }

    @Test
    void generatesTheRequestedCountAndDropsRepeatedQuestions() throws Exception {
        var cards = IntStream.rangeClosed(1, 20).mapToObj(i -> this.card("Pergunta " + i)).toList();
        var repeated = List.of(this.card(" já usada "), this.card("Nova"), this.card("NOVA"));
        var bodies = List.of(this.envelope(this.objectMapper.writeValueAsString(cards), "STOP"),
                this.envelope(this.objectMapper.writeValueAsString(repeated), "STOP"),
                this.envelope(this.objectMapper.writeValueAsString(repeated.subList(0, 1)), "STOP"));
        this.listen(exchange -> this.reply(exchange, 200, bodies.get(this.calls.get() - 1)), Duration.ofSeconds(5));
        var request = new FlashcardGenerationRequest("Astro", List.of(), 20, List.of("Já usada"));

        assertThat(this.geminiFlashcardGenerator.generate("a", request)).isEqualTo(cards);
        assertThat(this.geminiFlashcardGenerator.generate("b", request)).containsExactly(this.card("Nova"));
        assertThat(catchThrowableOfType(FlashcardGenerationException.class,
                () -> this.geminiFlashcardGenerator.generate("c", request)).reason()).isEqualTo(Reason.PROVIDER_FAILURE);
    }

    @Test
    void providerQuotaStopsOtherAccountsAndRecoversAfterRetryAfter() throws Exception {
        byte[] valid = this.envelope(CARDS, "STOP");
        this.listen(exchange -> {

            if (this.calls.get() == 1) {
                exchange.getResponseHeaders().set("Retry-After", "120");
                this.reply(exchange, 429, "detalhe privado do provedor".getBytes(StandardCharsets.UTF_8));
            } else {
                this.reply(exchange, 200, valid);
            }

        }, Duration.ofSeconds(5));
        var failure = this.failure("conta-A", Reason.QUOTA);
        assertThat(failure.getMessage()).isEqualTo("Cota do Gemini Free esgotada.");
        when(this.clock.instant()).thenReturn(this.start.plusSeconds(119));
        assertThat(this.failure("conta-B", Reason.QUOTA).retryAfterSeconds()).isEqualTo(1L);
        assertThat(this.calls.get()).isOne();
        when(this.clock.instant()).thenReturn(this.start.plusSeconds(120));
        assertThat(this.geminiFlashcardGenerator.generate("conta-B", INPUT)).hasSize(1);
        assertThat(this.calls.get()).isEqualTo(2);
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "invalid", "Thu, 3 Dec 2026 12:00:00 GMT"})
    void handlesMissingInvalidOrDatedProviderDelay(String delay) throws Exception {
        this.listen(exchange -> {

            if (!delay.isEmpty()) {
                exchange.getResponseHeaders().set("Retry-After", delay);
            }

            this.reply(exchange, 429, new byte[0]);
        }, Duration.ofSeconds(5));
        String expected = delay.startsWith("Thu") ? "172800" : "60";
        assertThat(this.failure("conta-A", Reason.QUOTA).retryAfterSeconds()).isEqualTo(Long.parseLong(expected));
        assertThat(this.failure("conta-B", Reason.QUOTA).retryAfterSeconds()).isEqualTo(Long.parseLong(expected));
        assertThat(this.calls.get()).isOne();
    }

    @Test
    void dailyBudgetCountsFailuresAcrossAccountsAndExpires() throws Exception {
        this.listen(exchange -> this.reply(exchange, 503, new byte[0]), Duration.ofSeconds(5));

        for (int i = 0; i < 10; i++) {
            this.failure("conta-" + i, Reason.PROVIDER_FAILURE);
        }

        assertThat(this.failure("outra", Reason.QUOTA).retryAfterSeconds()).isEqualTo(86400L);
        assertThat(this.calls.get()).isEqualTo(10);
        when(this.clock.instant()).thenReturn(this.start.plus(Duration.ofDays(1)));
        this.failure("outra", Reason.PROVIDER_FAILURE);
        assertThat(this.calls.get()).isEqualTo(11);
    }

    @Test
    void timeoutIncludesIncompleteBodyAndDoesNotRepeatThePost() throws Exception {
        var release = new CountDownLatch(1);
        this.listen(exchange -> {
            exchange.sendResponseHeaders(200, 10);
            exchange.getResponseBody().write('[');
            exchange.getResponseBody().flush();
            try {
                release.await(5, TimeUnit.SECONDS);
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
            }
        }, Duration.ofSeconds(1));

        try {
            this.failure("conta", Reason.TIMEOUT);
            this.failure("conta", Reason.QUOTA);
            assertThat(this.calls.get()).isOne();
        } finally {
            release.countDown();
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "[]", "{}", "texto", "[123]",
            "[{\"question\":1,\"answer\":true}]",
            "[{\"question\":\"q\",\"answer\":\" \"}]",
            "[{\"question\":\"q\",\"question\":\"p\",\"answer\":\"a\"}]",
            "[{\"question\":\"q\",\"answer\":\"a\",\"extra\":0}]",
            "[{\"question\":\"q\",\"answer\":\"a\"}] {}",
            "[{\"question\":\"q\",\"answer\":\"a\"}]",
            "[{\"question\":\"q\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\"]}]",
            "[{\"question\":\"q\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",\"d\",\"e\"]}]",
            "[{\"question\":\"q\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",1]}]",
            "[{\"question\":\"q\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",\" \"]}]",
            "[{\"question\":\"q\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",\" A \"]}]",
            "[{\"question\":\"q\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"B\",\"c\"]}]",
            "[{\"question\":\"q\",\"answer\":\"a\",\"wrongOptions\":\"b, c, d\"}]"})
    void rejectsInvalidGeneratedJsonWithoutPartialResults(String cards) throws Exception {
        byte[] body = this.envelope(cards, "STOP");
        this.listen(exchange -> this.reply(exchange, 200, body), Duration.ofSeconds(5));
        this.failure("conta", Reason.PROVIDER_FAILURE);
        assertThat(this.calls.get()).isOne();
    }

    @Test
    void rejectsIncompleteOversizedAndBlockedResponses() throws Exception {
        var bodies = List.of(
                this.envelope(CARDS, "MAX_TOKENS"),
                this.envelope(this.objectMapper.writeValueAsString(List.of(new Flashcard("Q", "x".repeat(2_001)))), "STOP"),
                this.envelope(this.objectMapper.writeValueAsString(List.of(new Flashcard("Q", "x".repeat(301),
                        List.of("a", "b", "c")))), "STOP"),
                this.envelope(this.objectMapper.writeValueAsString(List.of(new Flashcard("Q", "a",
                        List.of("x".repeat(301), "b", "c")))), "STOP"),
                this.envelope("[{},{},{},{}]", "STOP"),
                new byte[0], new byte[65_537],
                "{\"promptFeedback\":{\"blockReason\":\"SAFETY\"}}".getBytes(StandardCharsets.UTF_8));
        this.listen(exchange -> this.reply(exchange, 200, bodies.get(this.calls.get() - 1)), Duration.ofSeconds(5));

        for (int i = 0; i < bodies.size(); i++) {
            this.failure("conta-" + i, Reason.PROVIDER_FAILURE);
        }

        assertThat(this.calls.get()).isEqualTo(bodies.size());
    }

    private Flashcard card(String question) {
        return new Flashcard(question, "R", List.of("S", "T", "U"));
    }

    private void listen(HttpHandler handler, Duration timeout) throws IOException {
        this.httpServer.createContext("/generateContent", exchange -> {
            try (exchange) {
                this.calls.incrementAndGet();
                this.received.set(this.objectMapper.readTree(exchange.getRequestBody()));
                this.receivedKey.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
                handler.handle(exchange);
            }
        });
        URI uri = URI.create("http://127.0.0.1:" + this.httpServer.getAddress().getPort() + "/generateContent");
        this.geminiFlashcardGenerator = new GeminiFlashcardGenerator(this.objectMapper,
                this.validatorFactory.getValidator(), "chave-sintetica", uri, timeout, this.clock);
    }

    private FlashcardGenerationException failure(String account, Reason reason) {
        var failure = catchThrowableOfType(FlashcardGenerationException.class,
                () -> this.geminiFlashcardGenerator.generate(account, INPUT));
        assertThat(failure).isNotNull();
        assertThat(failure.reason()).isEqualTo(reason);
        return failure;
    }

    private byte[] envelope(String cards, String reason) throws IOException {
        return this.objectMapper.writeValueAsBytes(Map.of("candidates", List.of(Map.of("finishReason", reason,
                "content", Map.of("parts", List.of(Map.of("text", cards)))))));
    }

    private void reply(HttpExchange exchange, int status, byte[] body) throws IOException {
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
    }
}
