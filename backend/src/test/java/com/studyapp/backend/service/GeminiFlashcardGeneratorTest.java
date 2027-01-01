package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.studyapp.backend.api.ApiModels.Flashcard;
import com.studyapp.backend.api.ApiModels.FlashcardGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshAction;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshRequest;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshResult;
import com.studyapp.backend.api.ApiModels.FlashcardToRefresh;
import com.studyapp.backend.api.ApiModels.NotionPageReference;
import com.studyapp.backend.api.ApiModels.FlashcardStudiesGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardPartGenerationRequest;
import com.studyapp.backend.api.ApiModels.FlashcardStudyMetadata;
import com.studyapp.backend.api.ApiModels.FlashcardWithoutOptions;
import com.studyapp.backend.api.ApiModels.FlashcardWrongOptionsRequest;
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

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GeminiFlashcardGeneratorTest {
    private static final FlashcardGenerationRequest INPUT = new FlashcardGenerationRequest("Astro de teste",
            List.of("No catálogo fictício, Lumera tem sete luas."), null, null);
    private static final String CARDS = """
            [{"question":" Quantas luas tem Lumera? ","answerKind":"um número","answer":"Sete.","wrongOptions":[" Duas. ","Cinco.","Nove."]}]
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
                .isEqualTo("[\"question\",\"answerKind\",\"answer\",\"wrongOptions\",\"rightReason\",\"wrongReasons\"]");
        assertThat(body.at("/generationConfig/responseJsonSchema/items/properties").fieldNames())
                .toIterable().containsExactly("question", "answerKind", "answer", "wrongOptions", "rightReason", "wrongReasons");
        assertThat(body.at("/systemInstruction/parts/0/text").textValue()).contains("answerKind");
        assertThat(body.at("/generationConfig/responseJsonSchema/items/properties/wrongOptions/minItems").asInt())
                .isEqualTo(3);
        assertThat(body.at("/generationConfig/responseJsonSchema/items/properties/wrongOptions/maxItems").asInt())
                .isEqualTo(3);
        assertThat(body.toString()).doesNotContain("conta-A", "chave-sintetica");
        assertThat(this.receivedKey.get()).isEqualTo("chave-sintetica");
        assertThat(this.calls.get()).isOne();
    }

    @Test
    void asksForCardsInTheLanguageOfTheRequest() throws Exception {
        this.listen(exchange -> this.reply(exchange, 200, this.envelope(CARDS, "STOP")), Duration.ofSeconds(5));
        this.geminiFlashcardGenerator.generate("sem-pedido", INPUT);
        assertThat(this.sentPrompt()).contains("em português").doesNotContain("{language}");

        var request = new MockHttpServletRequest();
        request.addHeader("Accept-Language", "es-AR");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        try {
            this.geminiFlashcardGenerator.generate("espanhol", INPUT);
        } finally {
            RequestContextHolder.resetRequestAttributes();
        }

        assertThat(this.sentPrompt()).contains("em espanhol").doesNotContain("em português", "{language}");
    }

    private String sentPrompt() {
        return this.received.get().at("/systemInstruction/parts/0/text").textValue();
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
        // Ten were asked, but two short sentences hold only a few questions, so Gemini is asked for those.
        assertThat(material.path("cardCount").asInt()).isEqualTo(3);
        assertThat(material.path("previousQuestions").get(0).asText()).isEqualTo("O que é uma igualdade?");
        assertThat(body.at("/generationConfig/responseJsonSchema/maxItems").asInt()).isEqualTo(3);
        assertThat(body.toString()).contains("Uma equação preserva a igualdade.").doesNotContain(notionPageId)
                .doesNotContain("4b6f3a0e-7a39-4c55-9d0b-5f6f0c1d2e3f");
    }

    @Test
    void generatesTheRequestedCountAndDropsRepeatedQuestions() throws Exception {
        var cards = IntStream.rangeClosed(1, 20).mapToObj(i -> this.card("Pergunta " + i)).toList();
        var repeated = List.of(this.card(" já usada "), this.card("Nova"), this.card("NOVA"));
        var bodies = List.of(this.envelope(this.generated(cards), "STOP"),
                this.envelope(this.generated(repeated), "STOP"),
                this.envelope(this.generated(repeated.subList(0, 1)), "STOP"));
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
            "[{\"question\":\"q\",\"answerKind\":\"k\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\"]}]",
            "[{\"question\":\"q\",\"answerKind\":\"k\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",\"d\",\"e\"]}]",
            "[{\"question\":\"q\",\"answerKind\":\"k\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",1]}]",
            "[{\"question\":\"q\",\"answerKind\":\"k\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",\" \"]}]",
            "[{\"question\":\"q\",\"answerKind\":\"k\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",\" A \"]}]",
            "[{\"question\":\"q\",\"answerKind\":\"k\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"B\",\"c\"]}]",
            "[{\"question\":\"q\",\"answerKind\":\"k\",\"answer\":\"a\",\"wrongOptions\":\"b, c, d\"}]",
            "[{\"question\":\"q\",\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",\"d\"]}]",
            "[{\"question\":\"q\",\"answerKind\":1,\"answer\":\"a\",\"wrongOptions\":[\"b\",\"c\",\"d\"]}]"})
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
                this.envelope(this.generated(List.of(new Flashcard("Q", "x".repeat(2_001)))), "STOP"),
                this.envelope(this.generated(List.of(new Flashcard("Q", "x".repeat(301),
                        List.of("a", "b", "c")))), "STOP"),
                this.envelope(this.generated(List.of(new Flashcard("Q", "a",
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

    @Test
    void dropsCardsWhoseRightAnswerIsGivenAwayByItsLength() throws Exception {
        var fair = new Flashcard("Justa", "Produz ATP, a energia da célula",
                List.of("Produz proteínas a partir do RNA", "Produz glicose com a luz", "Guarda o DNA da célula"));
        var obvious = new Flashcard("Óbvia", "A mitocôndria produz ATP, a molécula que guarda a energia usada pela célula",
                List.of("Núcleo", "Mitose", "DNA"));
        this.listen(exchange -> this.reply(exchange, 200, this.envelope(this.generated(List.of(obvious, fair)), "STOP")),
                Duration.ofSeconds(5));

        assertThat(this.geminiFlashcardGenerator.generate("conta", new FlashcardGenerationRequest("Célula",
                List.of("Organelas."), 2, List.of()))).containsExactly(fair);
    }

    @Test
    void keepsTheReasonsOfEachChoiceAndTheCardWhenTheReasonsAreUnusable() throws Exception {
        String card = """
                {"question":"%s","answerKind":"k","answer":"a","wrongOptions":["b","c","d"],%s}""";
        String items = "[" + String.join(",",
                card.formatted("Com motivos", "\"rightReason\":\" Porque sim. \",\"wrongReasons\":[\"B\",\"C\",\"D\"]"),
                card.formatted("Faltando um", "\"rightReason\":\"A\",\"wrongReasons\":[\"B\",\"C\"]"),
                card.formatted("Em branco", "\"rightReason\":\"A\",\"wrongReasons\":[\"B\",\" \",\"D\"]"),
                card.formatted("Longo demais", "\"rightReason\":\"" + "x".repeat(301)
                        + "\",\"wrongReasons\":[\"B\",\"C\",\"D\"]"),
                card.formatted("Não é texto", "\"rightReason\":1,\"wrongReasons\":[\"B\",\"C\",\"D\"]")) + "]";
        byte[] response = this.envelope(items, "STOP");
        this.listen(exchange -> this.reply(exchange, 200, response), Duration.ofSeconds(5));

        var cards = this.geminiFlashcardGenerator.generate("conta", new FlashcardGenerationRequest("Célula",
                List.of("Organelas."), 5, List.of()));

        assertThat(cards).hasSize(5);
        assertThat(cards.getFirst().explanations()).containsExactly("Porque sim.", "B", "C", "D");
        assertThat(cards.subList(1, 5)).allSatisfy(other -> assertThat(other.explanations()).isEmpty());
    }

    @Test
    void completesWrongOptionsOfSavedCardsAndLeavesOutTheOnesItGotWrong() throws Exception {
        var request = new FlashcardWrongOptionsRequest("Astro", List.of(
                new FlashcardWithoutOptions("Quantas luas tem Lumera?", "Sete"),
                new FlashcardWithoutOptions("Qual é a cor de Lumera?", "Azul"),
                new FlashcardWithoutOptions("Quem descobriu Lumera?", "Ana Sol"),
                new FlashcardWithoutOptions("Em que ano?", "1901")),
                List.of(new FlashcardStudyMetadata(LocalDate.parse("2026-12-16"), "Lumera tem sete luas.", 30, 1)));
        String items = """
                [{"question":"  quantas luas tem  Lumera? ","answerKind":"um número","shortAnswer":"Sete",
                  "wrongOptions":["Duas"," Cinco ","Nove"],"rightReason":" São sete órbitas. ",
                  "wrongReasons":["São os anéis.","São os polos.","É a idade."]},
                 {"question":"Quem descobriu Lumera?","answerKind":"uma pessoa","shortAnswer":"Ana Sol",
                  "wrongOptions":["Rui Lua","Eva Mar","Iara"]},
                 {"question":"Quem descobriu Lumera?","answerKind":"uma pessoa","shortAnswer":"Ana Sol",
                  "wrongOptions":["Rui Lua","Eva Mar","Iara"]},
                 {"question":"Em que ano?","answerKind":"um ano","shortAnswer":"1901",
                  "wrongOptions":["1902","1902","1890"]}]
                """;
        byte[] cards = this.envelope(CARDS, "STOP");
        byte[] options = this.envelope(items, "STOP");
        this.listen(exchange -> this.reply(exchange, 200, this.calls.get() == 1 ? cards : options),
                Duration.ofSeconds(5));

        // The review asks for options right after generating; the per-account wait does not block it.
        this.geminiFlashcardGenerator.generate("conta", INPUT);
        assertThat(this.geminiFlashcardGenerator.completeWrongOptions("conta", request)).containsExactly(
                new Flashcard("Quantas luas tem Lumera?", "Sete", List.of("Duas", "Cinco", "Nove"), null, null, null,
                        List.of("São sete órbitas.", "São os anéis.", "São os polos.", "É a idade.")),
                new Flashcard("Quem descobriu Lumera?", "Ana Sol", List.of("Rui Lua", "Eva Mar", "Iara")));

        JsonNode body = this.received.get();
        JsonNode material = this.objectMapper.readTree(body.at("/contents/0/parts/0/text").textValue());
        assertThat(material).isEqualTo(this.objectMapper.valueToTree(Map.of("subject", "Astro",
                "cards", request.cards(), "studies", request.studies(), "notionSources", List.of())));
        assertThat(body.at("/systemInstruction/parts/0/text").textValue()).contains("alternativas erradas");
        assertThat(body.at("/generationConfig/responseJsonSchema/minItems").asInt()).isEqualTo(4);
        assertThat(body.at("/generationConfig/responseJsonSchema/maxItems").asInt()).isEqualTo(4);
        assertThat(body.at("/generationConfig/responseJsonSchema/items/properties").fieldNames())
                .toIterable().containsExactly("question", "answerKind", "shortAnswer", "wrongOptions", "rightReason",
                        "wrongReasons");
        assertThat(catchThrowableOfType(FlashcardGenerationException.class,
                () -> this.geminiFlashcardGenerator.completeWrongOptions("conta", request)).reason())
                .isEqualTo(Reason.QUOTA);
    }

    @Test
    void wrongOptionsUseTheTextOfTheLinkedNotionPagesWithinTheirOwnLimit() throws Exception {
        // Cards and studies already near their limit still leave room for the pages of the subject.
        var studies = java.util.Collections.nCopies(9,
                new FlashcardStudyMetadata(LocalDate.parse("2026-12-16"), "x".repeat(2_000), 30, 1));
        var request = new FlashcardWrongOptionsRequest("Astro",
                List.of(new FlashcardWithoutOptions("Qual é a cor de Lumera?", "Azul")), studies);
        var notion = List.of(new NotionSource("Planetas", "y".repeat(11_000)));
        String items = """
                [{"question":"Qual é a cor de Lumera?","answerKind":"uma cor","shortAnswer":"Azul",
                  "wrongOptions":["Verde","Roxa","Cinza"]}]
                """;
        byte[] options = this.envelope(items, "STOP");
        this.listen(exchange -> this.reply(exchange, 200, options), Duration.ofSeconds(5));

        this.geminiFlashcardGenerator.completeWrongOptions("conta", request, notion);

        JsonNode body = this.received.get();
        JsonNode material = this.objectMapper.readTree(body.at("/contents/0/parts/0/text").textValue());
        assertThat(material.path("notionSources").get(0).path("title").asText()).isEqualTo("Planetas");
        assertThat(material.path("notionSources").get(0).path("content").asText()).hasSize(11_000);
        assertThat(body.at("/systemInstruction/parts/0/text").textValue()).contains("notionSources");

        var tooMuch = List.of(new NotionSource("Planetas", "y".repeat(15_000)));
        assertThatThrownBy(() -> this.geminiFlashcardGenerator.completeWrongOptions("conta", request, tooMuch))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cardsFromNotionPagesKeepTheirPageAndItsLastEditWithoutSendingIdsToGemini() throws Exception {
        String pageA = "11111111-1111-4111-8111-111111111111";
        String pageB = "22222222-2222-4222-8222-222222222222";
        Instant editedA = Instant.parse("2026-12-20T10:00:00Z");
        var sources = List.of(new NotionSource("Luas", "Lumera tem sete luas.", pageA, editedA),
                new NotionSource("Anéis", "Lumera tem dois anéis.", pageB, Instant.parse("2026-12-21T10:00:00Z")));
        var request = new FlashcardStudiesGenerationRequest("Astro", List.of(), null, null, 4, null);
        String items = """
                [{"question":"Quantas luas?","answerKind":"um número","answer":"Sete","wrongOptions":["Duas","Cinco","Nove"],"notionSource":1},
                 {"question":"Quantos anéis?","answerKind":"um número","answer":"Dois","wrongOptions":["Um","Três","Seis"],"notionSource":0},
                 {"question":"Qual a cor?","answerKind":"uma cor","answer":"Azul","wrongOptions":["Verde","Roxa","Cinza"],"notionSource":9}]
                """;
        byte[] response = this.envelope(items, "STOP");
        this.listen(exchange -> this.reply(exchange, 200, response), Duration.ofSeconds(5));

        var cards = this.geminiFlashcardGenerator.generate("conta", request, sources);

        assertThat(cards).extracting(Flashcard::sourcePageId).containsExactly(pageA, null, null);
        assertThat(cards.getFirst().sourceEditedAt()).isEqualTo(editedA);
        assertThat(cards.get(1).sourceEditedAt()).isNull();
        JsonNode body = this.received.get();
        String material = body.at("/contents/0/parts/0/text").textValue();
        // Gemini only sees the number of each page.
        assertThat(material).doesNotContain(pageA).doesNotContain(pageB).doesNotContain("2026-12-20");
        assertThat(this.objectMapper.readTree(material).at("/notionSources/1/source").intValue()).isEqualTo(2);
        assertThat(body.at("/generationConfig/responseJsonSchema/items/properties").fieldNames()).toIterable()
                .containsExactly("question", "answerKind", "answer", "wrongOptions", "rightReason", "wrongReasons",
                        "notionSource");
    }

    @Test
    void allTheContentIsGeneratedPartByPartEachWithOnlyItsOwnMaterialAndCountsInTheQuota() throws Exception {
        String content = java.util.stream.IntStream.rangeClosed(1, 3)
                .mapToObj(section -> "## Parte " + section + "\n" + "Fato número %d. ".formatted(section).repeat(300))
                .reduce((first, second) -> first + "\n" + second)
                .orElseThrow();
        var sources = List.of(new NotionSource("Astro", content, "11111111-1111-4111-8111-111111111111",
                Instant.parse("2026-12-20T10:00:00Z")));
        var request = new FlashcardStudiesGenerationRequest("Astro", List.of(), null, null, 20,
                List.of("Pergunta já feita?"));
        this.listen(exchange -> this.reply(exchange, 200, this.envelope(CARDS, "STOP")), Duration.ofSeconds(5));
        assertThat(this.geminiFlashcardGenerator.remainingGenerations()).isEqualTo(10);

        for (int part = 1; part <= 3; part++) {
            // The parts of one generation follow each other without the wait between requests.
            var response = this.geminiFlashcardGenerator.generatePart("conta",
                    new FlashcardPartGenerationRequest(request, part, true), sources);

            assertThat(response.part()).isEqualTo(part);
            assertThat(response.partCount()).isEqualTo(3);
            assertThat(response.cards()).hasSize(1);
            JsonNode material = this.objectMapper.readTree(
                    this.received.get().at("/contents/0/parts/0/text").textValue());
            String sent = material.at("/notionSources/0/content").asText();
            assertThat(sent).startsWith("## Parte " + part).doesNotContain("## Parte " + (part % 3 + 1));
            assertThat(material.path("previousQuestions").get(0).asText()).isEqualTo("Pergunta já feita?");
            assertThat(material.path("cardCount").asInt()).isBetween(3, 20);
        }

        assertThat(this.geminiFlashcardGenerator.remainingGenerations()).isEqualTo(7);
        // Asking for the same part again right away still waits, like any other generation.
        var again = catchThrowableOfType(FlashcardGenerationException.class, () -> this.geminiFlashcardGenerator
                .generatePart("conta", new FlashcardPartGenerationRequest(request, 3, true), sources));
        assertThat(again.reason()).isEqualTo(Reason.QUOTA);
        // Short material has a single part; a second one does not exist and never reaches Gemini.
        when(this.clock.instant()).thenReturn(this.start.plusSeconds(120));
        var shortRequest = new FlashcardStudiesGenerationRequest("Astro",
                List.of(new FlashcardStudyMetadata(LocalDate.parse("2026-12-16"), "Curto.", 30, 1)),
                null, null, 20, null);
        assertThatThrownBy(() -> this.geminiFlashcardGenerator.generatePart("conta",
                new FlashcardPartGenerationRequest(shortRequest, 2, true), List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(this.calls.get()).isEqualTo(3);
    }

    @Test
    void moreQuestionsThanOneCallUseTheWholeMaterialAgainAndSendTheQuestionsAlreadyMade() throws Exception {
        this.listen(exchange -> this.reply(exchange, 200, this.envelope(CARDS, "STOP")), Duration.ofSeconds(5));
        var request = new FlashcardStudiesGenerationRequest("Astro",
                List.of(new FlashcardStudyMetadata(LocalDate.parse("2026-12-16"), "Lumera tem sete luas.", 30, 1)),
                null, null, 10, List.of("De que cor é Lumera?"));
        var longPage = List.of(new NotionSource("Astro", "Um fato sobre Lumera. ".repeat(500)));

        var response = this.geminiFlashcardGenerator.generatePart("conta",
                new FlashcardPartGenerationRequest(request, 2, false), longPage);

        assertThat(response.partCount()).isEqualTo(1);
        JsonNode material = this.objectMapper.readTree(this.received.get().at("/contents/0/parts/0/text").textValue());
        assertThat(material.at("/studies/0/description").asText()).isEqualTo("Lumera tem sete luas.");
        assertThat(material.path("cardCount").asInt()).isEqualTo(10);
        assertThat(material.path("previousQuestions").get(0).asText()).isEqualTo("De que cor é Lumera?");
        assertThat(response.cards()).extracting(Flashcard::question).containsExactly("Quantas luas tem Lumera?");
    }

    @Test
    void materialThatTheFirstCallAlreadyCoveredSkipsTheSecondWithoutUsingTheQuota() throws Exception {
        this.listen(exchange -> this.reply(exchange, 200, this.envelope(CARDS, "STOP")), Duration.ofSeconds(5));
        var request = new FlashcardStudiesGenerationRequest("Astro",
                List.of(new FlashcardStudyMetadata(LocalDate.parse("2026-12-16"), "Lumera tem sete luas.", 30, 1)),
                null, null, 10, null);

        var size = this.geminiFlashcardGenerator.materialSize(request, List.of());
        var response = this.geminiFlashcardGenerator.generatePart("conta",
                new FlashcardPartGenerationRequest(request, 2, false), List.of());

        assertThat(size.estimatedCards()).isEqualTo(3);
        assertThat(size.partCount()).isEqualTo(1);
        assertThat(response.cards()).isEmpty();
        assertThat(this.calls.get()).isZero();
        assertThat(this.geminiFlashcardGenerator.remainingGenerations()).isEqualTo(10);
    }

    @Test
    void refreshKeepsCorrectsOrRemovesEachCardAndLeavesOutWhatCameBackWrong() throws Exception {
        var ids = IntStream.range(0, 5).mapToObj(index -> "0000000%d-0000-4000-8000-000000000000".formatted(index))
                .toList();
        var request = new FlashcardRefreshRequest("Astro",
                new NotionPageReference("33333333-3333-4333-8333-333333333333", "11111111-1111-4111-8111-111111111111"),
                List.of(new FlashcardToRefresh(ids.get(0), "Quantas luas?", "Sete"),
                        new FlashcardToRefresh(ids.get(1), "Quantos anéis?", "Dois"),
                        new FlashcardToRefresh(ids.get(2), "Qual a cor?", "Azul"),
                        new FlashcardToRefresh(ids.get(3), "Qual o tamanho?", "Grande"),
                        new FlashcardToRefresh(ids.get(4), "Qual a órbita?", "Elíptica")));
        Instant edited = Instant.parse("2026-12-22T09:00:00Z");
        var page = new NotionSource("Lumera", "Lumera tem oito luas e não tem anéis.", ids.get(0), edited);
        String blank = "\"newQuestion\":\"\",\"answerKind\":\"\",\"answer\":\"\",\"shortAnswer\":\"\",\"wrongOptions\":[\"\",\"\",\"\"]";
        String items = """
                [{"question":"Quantas luas?","action":"UPDATE","newQuestion":"Quantas luas tem Lumera?","answerKind":"um número","answer":"Oito","shortAnswer":"","wrongOptions":["Sete","Dez","Doze"],"rightReason":"Certa","wrongReasons":["Era antes","B","C"]},
                 {"question":"Quantos anéis?","action":"REMOVE",%1$s},
                 {"question":"Qual a cor?","action":"KEEP",%1$s},
                 {"question":"Outra pergunta","action":"KEEP",%1$s},
                 {"question":"Qual a órbita?","action":"UPDATE","newQuestion":"Qual a órbita?","answerKind":"uma forma","answer":"Oito","shortAnswer":"","wrongOptions":["Oito","Circular","Reta"]}]
                """.formatted(blank);
        byte[] response = this.envelope(items, "STOP");
        this.listen(exchange -> this.reply(exchange, 200, response), Duration.ofSeconds(5));

        var refreshed = this.geminiFlashcardGenerator.refresh("conta", request, page);

        assertThat(refreshed.pageEditedAt()).isEqualTo(edited);
        // The fourth echoed another question and the fifth repeated its answer among the wrong ones.
        assertThat(refreshed.cards()).containsExactly(
                new FlashcardRefreshResult(ids.get(0), FlashcardRefreshAction.UPDATE, "Quantas luas tem Lumera?",
                        "Oito", List.of("Sete", "Dez", "Doze"), null, List.of("Certa", "Era antes", "B", "C")),
                new FlashcardRefreshResult(ids.get(1), FlashcardRefreshAction.REMOVE, null, null, List.of(), null, List.of()),
                new FlashcardRefreshResult(ids.get(2), FlashcardRefreshAction.KEEP, null, null, List.of(), null, List.of()));
        JsonNode body = this.received.get();
        assertThat(body.at("/contents/0/parts/0/text").textValue()).doesNotContain(ids.get(0))
                .contains("oito luas");
        assertThat(body.at("/systemInstruction/parts/0/text").textValue()).contains("KEEP", "UPDATE", "REMOVE");
    }

    @Test
    void longAnswersGetAShortVersionAmongTheChoicesAndShortOnesKeepTheirOwn() throws Exception {
        String longAnswer = "Diferentes tipos de NoSQL servem para finalidades distintas. ".repeat(6).strip();
        var request = new FlashcardWrongOptionsRequest("Banco", List.of(
                new FlashcardWithoutOptions("Tipos de NoSQL?", longAnswer),
                new FlashcardWithoutOptions("Sem resumo?", longAnswer),
                new FlashcardWithoutOptions("Resumo enorme?", longAnswer),
                new FlashcardWithoutOptions("Curta?", "Redis")), null);
        String items = """
                [{"question":"Tipos de NoSQL?","answerKind":"tipos","shortAnswer":" Chave-valor, documento e grafo ",
                  "wrongOptions":["Tabela, visão e índice","Linha, coluna e célula","Árvore, heap e fila"]},
                 {"question":"Sem resumo?","answerKind":"tipos","shortAnswer":" ",
                  "wrongOptions":["Tabela, visão e índice","Linha, coluna e célula","Árvore, heap e fila"]},
                 {"question":"Resumo enorme?","answerKind":"tipos","shortAnswer":"%s",
                  "wrongOptions":["Tabela, visão e índice","Linha, coluna e célula","Árvore, heap e fila"]},
                 {"question":"Curta?","answerKind":"um banco","shortAnswer":"Redis, um banco chave-valor",
                  "wrongOptions":["MySQL","Oracle","SQLite"]}]
                """.formatted("x".repeat(301));
        this.listen(exchange -> this.reply(exchange, 200, this.envelope(items, "STOP")), Duration.ofSeconds(5));

        assertThat(this.geminiFlashcardGenerator.completeWrongOptions("conta", request)).containsExactly(
                new Flashcard("Tipos de NoSQL?", longAnswer,
                        List.of("Tabela, visão e índice", "Linha, coluna e célula", "Árvore, heap e fila"),
                        "Chave-valor, documento e grafo"),
                new Flashcard("Curta?", "Redis", List.of("MySQL", "Oracle", "SQLite")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"[]", "{}", "texto",
            "[{\"question\":\"Q\",\"answerKind\":\"k\",\"shortAnswer\":\"a\",\"wrongOptions\":[\"b\",\"c\",\"d\"]}]"})
    void rejectsWrongOptionsWhenTheListDoesNotMatchTheCards(String items) throws Exception {
        this.listen(exchange -> this.reply(exchange, 200, this.envelope(items, "STOP")), Duration.ofSeconds(5));
        var request = new FlashcardWrongOptionsRequest("Astro", List.of(new FlashcardWithoutOptions("Q", "a"),
                new FlashcardWithoutOptions("P", "z")), null);

        assertThat(catchThrowableOfType(FlashcardGenerationException.class,
                () -> this.geminiFlashcardGenerator.completeWrongOptions("conta", request)).reason())
                .isEqualTo(Reason.PROVIDER_FAILURE);
    }

    private Flashcard card(String question) {
        return new Flashcard(question, "R", List.of("S", "T", "U"));
    }

    private String generated(List<Flashcard> cards) throws IOException {
        return this.objectMapper.writeValueAsString(cards.stream().map(card -> {
            var item = new LinkedHashMap<String, Object>();
            item.put("question", card.question());
            item.put("answerKind", "um tipo");
            item.put("answer", card.answer());
            item.put("wrongOptions", card.wrongOptions());
            return item;
        }).toList());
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
