package com.studyapp.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.service.AccountEmailSender;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.availability.AvailabilityChangeEvent;
import org.springframework.boot.availability.ReadinessState;
import org.springframework.context.ApplicationContext;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

@SpringBootTest(properties = "studyapp.gemini.free-enabled=false")
@AutoConfigureMockMvc
class StudyApiIntegrationTest {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private AccountEmailSender emailSender;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void exposesOnlyReadinessToUnauthenticatedProbes(@Autowired ApplicationContext context) throws Exception {
        this.mockMvc.perform(get("/health")).andExpect(status().isOk()).andExpect(content().string(""));
        this.mockMvc.perform(get("/api/studies")).andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/health")).andExpect(status().isUnauthorized());
        AvailabilityChangeEvent.publish(context, ReadinessState.REFUSING_TRAFFIC);

        try {
            this.mockMvc.perform(get("/health")).andExpect(status().isServiceUnavailable())
                    .andExpect(content().string(""));
        } finally {
            AvailabilityChangeEvent.publish(context, ReadinessState.ACCEPTING_TRAFFIC);
        }
    }

    @Test
    void notionRoutesRequireAuthenticationAndConnectingStaysDisabledWithoutServerSecrets() throws Exception {
        this.mockMvc.perform(post("/api/notion/pages/search")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"Biologia\"}"))
                .andExpect(status().isUnauthorized());

        String token = this.registerAccount();
        this.mockMvc.perform(get("/api/notion/connections").header("Authorization", bearer(token)))
                .andExpect(status().isOk()).andExpect(content().json("[]"));
        this.mockMvc.perform(post("/api/notion/oauth/authorize").header("Authorization", bearer(token)))
                .andExpect(status().isServiceUnavailable());
        this.mockMvc.perform(post("/api/notion/pages/search")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"query\":\"Biologia\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void recordsStudyCreatesFirstReviewAndUpdatesSummary() throws Exception {
        String token = registerAccount();
        String payload = studyPayload(LocalDate.now().minusDays(1), "Java " + UUID.randomUUID());

        mockMvc.perform(post("/api/studies")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.subject").isNotEmpty());

        mockMvc.perform(get("/api/reviews").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].dueDate").value(LocalDate.now().toString()));
        mockMvc.perform(get("/api/studies/summary").header("Authorization", bearer(token)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.monthlyStudyHours").isNumber());
    }

    @Test
    void rejectsStudyDatesInFuture() throws Exception {
        String token = registerAccount();
        mockMvc.perform(post("/api/studies")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(studyPayload(LocalDate.now().plusDays(1), "Java")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void flashcardReviewAdvancesByDifficultyAndDoesNotCreateStudy() throws Exception {
        String token = registerAccount();
        String subject = "Cards " + UUID.randomUUID();
        mockMvc.perform(post("/api/studies")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(studyPayload(LocalDate.now().minusDays(1), subject)))
                .andExpect(status().isCreated());

        JsonNode reviews = objectMapper.readTree(mockMvc.perform(
                        get("/api/reviews").header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString());
        String reviewId = null;

        for (JsonNode review : reviews) {

            if (subject.equals(review.get("subject").asText())) {
                reviewId = review.get("id").asText();
            }

        }

        assertThat(reviewId).isNotBlank();
        int studiesBefore = objectMapper.readTree(mockMvc.perform(
                        get("/api/studies").header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString()).size();

        mockMvc.perform(post("/api/reviews/{id}/flashcards/complete", reviewId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"difficulty":"EASY"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intervalIndex").value(1))
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now().plusDays(7).toString()));

        mockMvc.perform(post("/api/reviews/{id}/flashcards/complete", reviewId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"difficulty":"HARD"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intervalIndex").value(1))
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now().plusDays(7).toString()));

        mockMvc.perform(post("/api/reviews/{id}/flashcards/complete", reviewId)
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"difficulty":"AGAIN"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.intervalIndex").value(0))
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now().plusDays(1).toString()));

        assertThat(objectMapper.readTree(mockMvc.perform(
                get("/api/studies").header("Authorization", bearer(token)))
                .andReturn().getResponse().getContentAsString()).size()).isEqualTo(studiesBefore);
    }

    @Test
    void savesAndSyncsWrongOptionsAndKeepsOlderCardsWithout() throws Exception {
        String token = this.bearer(this.registerAccount());
        String choice = """
                {"subject":"Biologia","question":"Qual organela produz ATP?","answer":" Mitocôndria ",
                 "wrongOptions":[" Ribossomo ","Lisossomo","Complexo de Golgi"]}
                """;
        String created = this.mockMvc.perform(post("/api/flashcards").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(choice))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.answer").value("Mitocôndria"))
                .andExpect(jsonPath("$.wrongOptions[0]").value("Ribossomo"))
                .andReturn().getResponse().getContentAsString();
        String id = this.objectMapper.readTree(created).path("id").asText();
        this.mockMvc.perform(get("/api/flashcards/{id}", id).header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.wrongOptions.length()").value(3))
                .andExpect(jsonPath("$.wrongOptions[2]").value("Complexo de Golgi"));

        String plain = this.mockMvc.perform(post("/api/flashcards").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Biologia\",\"question\":\"O que é DNA?\",\"answer\":\"Material genético.\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.wrongOptions").doesNotExist())
                .andReturn().getResponse().getContentAsString();

        var invalidOptions = List.of("[\"a\",\"b\"]", "[\"a\",\"b\",\"c\",\"d\"]", "[\"a\",\"A \",\"c\"]",
                "[\"a\",\"b\",\" mitocôndria\"]", "[\"a\",\"b\",\" \"]", "[\"a\",\"b\",1]", "[\"a\",\"b\",null]",
                "[\"a\",\"b\",\"" + "c".repeat(301) + "\"]", "\"a, b, c\"");

        for (String options : invalidOptions) {
            this.mockMvc.perform(post("/api/flashcards").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"subject\":\"Biologia\",\"question\":\"Q\",\"answer\":\"Mitocôndria\","
                                    + "\"wrongOptions\":" + options + "}"))
                    .andExpect(status().isBadRequest());
        }

        JsonNode download = this.objectMapper.readTree(this.mockMvc.perform(post("/api/sync")
                        .header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cursor\":0,\"changes\":[]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode changes = download.path("changes");
        assertThat(changes.get(0).path("payload").path("wrongOptions").size()).isEqualTo(3);
        assertThat(changes.get(1).path("payload").has("wrongOptions")).isFalse();

        String plainId = this.objectMapper.readTree(plain).path("id").asText();
        String edit = """
                {"cursor":%d,"changes":[{"changeId":"%s","entityType":"FLASHCARD","entityId":"%s",
                 "operation":"UPSERT","baseVersion":1,"payload":{"subject":"Biologia","question":"O que é DNA?",
                 "answer":"Material genético","wrongOptions":["Proteína","Lipídio","Açúcar"]}}]}
                """.formatted(download.path("cursor").asLong(), UUID.randomUUID(), plainId);
        this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"cursor":0,"changes":[{"changeId":"%s","entityType":"STUDY","entityId":"%s",
                                 "operation":"UPSERT","baseVersion":0}]}
                                """.formatted(UUID.randomUUID(), UUID.randomUUID())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CHANGE"))
                .andExpect(jsonPath("$.detail").value("A alteração está sem conteúdo."));

        this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"cursor":0,"changes":[{"changeId":"%s","entityType":"STUDY","entityId":"%s",
                                 "operation":"UPSERT","baseVersion":0,"payload":{"date":"%s","subject":"Biologia",
                                 "description":"","durationMinutes":25,"sessionCount":1}}]}
                                """.formatted(UUID.randomUUID(), UUID.randomUUID(), LocalDate.now().plusDays(2))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("STUDY_DATE_IN_FUTURE"));

        this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk());
        this.mockMvc.perform(get("/api/flashcards/{id}", plainId).header("Authorization", token))
                .andExpect(jsonPath("$.wrongOptions[1]").value("Lipídio"));

        String repeated = """
                {"cursor":0,"changes":[{"changeId":"%s","entityType":"FLASHCARD","entityId":"%s",
                 "operation":"UPSERT","baseVersion":2,"payload":{"subject":"Biologia","question":"O que é DNA?",
                 "answer":"Material genético","wrongOptions":["Proteína","proteína","Açúcar"]}}]}
                """.formatted(UUID.randomUUID(), plainId);
        this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(repeated))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void savesAndSyncsTheExplanationOfEachChoice() throws Exception {
        String token = this.bearer(this.registerAccount("192.0.2.12"));
        String card = """
                {"subject":"Biologia","question":"Q","answer":"R","wrongOptions":["a","b","c"],"explanations":%s}""";
        String created = this.mockMvc.perform(post("/api/flashcards").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(card.formatted("[\" certa \",\"1\",\"2\",\"3\"]")))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        String id = this.objectMapper.readTree(created).path("id").asText();
        this.mockMvc.perform(get("/api/flashcards/{id}", id).header("Authorization", token))
                .andExpect(jsonPath("$.explanations.length()").value(4))
                .andExpect(jsonPath("$.explanations[0]").value("certa"));

        for (String invalid : List.of("[\"1\",\"2\",\"3\"]", "[\"1\",\"2\",\"3\",\" \"]", "[\"1\",\"2\",\"3\",null]",
                "[\"1\",\"2\",\"3\",4]", "[\"1\",\"2\",\"3\",\"" + "x".repeat(301) + "\"]", "\"texto\"")) {
            this.mockMvc.perform(post("/api/flashcards").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(card.formatted(invalid)))
                    .andExpect(status().isBadRequest());
        }

        this.mockMvc.perform(post("/api/flashcards").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"B\",\"question\":\"Q\",\"answer\":\"R\","
                                + "\"explanations\":[\"1\",\"2\",\"3\",\"4\"]}"))
                .andExpect(status().isBadRequest());

        String upload = """
                {"cursor":0,"changes":[{"changeId":"%s","entityType":"FLASHCARD","entityId":"%s",
                 "operation":"UPSERT","baseVersion":%d,"payload":%s}]}
                """;
        this.mockMvc.perform(post("/api/sync").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(upload.formatted(UUID.randomUUID(), id, 1,
                                card.formatted("[\"nova\",\"1\",\"2\",\"3\"]"))))
                .andExpect(status().isOk());
        this.mockMvc.perform(get("/api/flashcards/{id}", id).header("Authorization", token))
                .andExpect(jsonPath("$.explanations[0]").value("nova"));

        // An edited card comes back without the reasons, and they must not survive on the server.
        this.mockMvc.perform(post("/api/sync").header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(upload.formatted(UUID.randomUUID(), id, 2,
                                "{\"subject\":\"Biologia\",\"question\":\"Q2\",\"answer\":\"R\"}")))
                .andExpect(status().isOk());
        this.mockMvc.perform(get("/api/flashcards/{id}", id).header("Authorization", token))
                .andExpect(jsonPath("$.question").value("Q2"))
                .andExpect(jsonPath("$.explanations").doesNotExist());
    }

    @Test
    void savesAndSyncsTheShortAnswerOfALongAnswer() throws Exception {
        String token = this.bearer(this.registerAccount());
        String longAnswer = "ACID garante atomicidade, consistência, isolamento e durabilidade. ".repeat(6).strip();
        String card = """
                {"subject":"Banco","question":"ACID ou BASE?","answer":"%s","wrongOptions":["a","b","c"],
                 "shortAnswer":" ACID para transações; BASE para escala. "}
                """.formatted(longAnswer);
        String created = this.mockMvc.perform(post("/api/flashcards").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(card))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.shortAnswer").value("ACID para transações; BASE para escala."))
                .andReturn().getResponse().getContentAsString();
        String id = this.objectMapper.readTree(created).path("id").asText();
        this.mockMvc.perform(get("/api/flashcards/{id}", id).header("Authorization", token))
                .andExpect(jsonPath("$.answer").value(longAnswer))
                .andExpect(jsonPath("$.shortAnswer").value("ACID para transações; BASE para escala."));

        for (String invalid : List.of("\" \"", "\"" + "x".repeat(301) + "\"", "123", "\"A\"")) {
            this.mockMvc.perform(post("/api/flashcards").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"subject\":\"Banco\",\"question\":\"Q\",\"answer\":\"Longa\","
                                    + "\"wrongOptions\":[\"a\",\"b\",\"c\"],\"shortAnswer\":" + invalid + "}"))
                    .andExpect(status().isBadRequest());
        }

        JsonNode download = this.objectMapper.readTree(this.mockMvc.perform(post("/api/sync")
                        .header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cursor\":0,\"changes\":[]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        assertThat(download.path("changes").get(0).path("payload").path("shortAnswer").asText())
                .isEqualTo("ACID para transações; BASE para escala.");

        String edit = """
                {"cursor":%d,"changes":[{"changeId":"%s","entityType":"FLASHCARD","entityId":"%s",
                 "operation":"UPSERT","baseVersion":1,"payload":{"subject":"Banco","question":"ACID ou BASE?",
                 "answer":"%s","wrongOptions":["a","b","c"],"shortAnswer":"Resumo novo"}}]}
                """.formatted(download.path("cursor").asLong(), UUID.randomUUID(), id, longAnswer);
        this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk());
        this.mockMvc.perform(get("/api/flashcards/{id}", id).header("Authorization", token))
                .andExpect(jsonPath("$.shortAnswer").value("Resumo novo"));

        String notText = """
                {"cursor":0,"changes":[{"changeId":"%s","entityType":"FLASHCARD","entityId":"%s",
                 "operation":"UPSERT","baseVersion":2,"payload":{"subject":"Banco","question":"ACID ou BASE?",
                 "answer":"Longa","shortAnswer":7}}]}
                """.formatted(UUID.randomUUID(), id);
        this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(notText))
                .andExpect(status().is4xxClientError());
    }

    @Test
    void generationRequiresAuthenticationAndValidatesInputBeforeUsingQuota() throws Exception {
        String route = "/api/flashcards/generate";
        String token = this.bearer(this.registerAccount());
        String subjectOnly = """
                {"subject":"Catálogo sintético","studySummaries":[]}
                """;
        this.mockMvc.perform(post(route).contentType(MediaType.APPLICATION_JSON).content(subjectOnly))
                .andExpect(status().isUnauthorized());

        var invalidRequests = List.of(
                new FlashcardRequest(" ", List.of()), new FlashcardRequest("a".repeat(121), List.of()),
                new FlashcardRequest("A", null), new FlashcardRequest("A", Collections.nCopies(101, "a")),
                new FlashcardRequest("A", Collections.singletonList(null)), new FlashcardRequest("A", List.of(" ")),
                new FlashcardRequest("A", List.of("x\0y")), new FlashcardRequest("A", List.of("x".repeat(2_001))),
                new FlashcardRequest("A", Collections.nCopies(5, "x".repeat(1_601))));

        for (FlashcardRequest invalid : invalidRequests) {
            this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                            .content(this.objectMapper.writeValueAsBytes(invalid)))
                    .andExpect(status().isBadRequest());
        }

        for (String invalid : List.of("\"cardCount\":0", "\"cardCount\":21", "\"previousQuestions\":[\" \"]")) {
            this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                            .content("{\"subject\":\"A\",\"studySummaries\":[]," + invalid + "}"))
                    .andExpect(status().isBadRequest());
        }

        this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":123,\"studySummaries\":[]}"))
                .andExpect(status().isBadRequest());
        this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"A\",\"studySummaries\":[true]}"))
                .andExpect(status().isBadRequest());
        this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(subjectOnly))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Geração pelo Gemini Free desativada."));
    }

    @Test
    void wrongOptionsRequireAuthenticationAndValidateCardsBeforeUsingQuota() throws Exception {
        String route = "/api/flashcards/wrong-options";
        String token = this.bearer(this.registerAccount());
        String valid = """
                {"subject":"Astro","cards":[{"question":"Quantas luas tem Lumera?","answer":"Sete"}]}
                """;
        this.mockMvc.perform(post(route).contentType(MediaType.APPLICATION_JSON).content(valid))
                .andExpect(status().isUnauthorized());

        String card = "{\"question\":\"Q\",\"answer\":\"a\"}";
        var invalidRequests = List.of(
                "{\"subject\":\"Astro\",\"cards\":[]}",
                "{\"subject\":\"Astro\"}",
                "{\"subject\":\" \",\"cards\":[" + card + "]}",
                "{\"subject\":123,\"cards\":[" + card + "]}",
                "{\"subject\":\"Astro\",\"cards\":[" + String.join(",", Collections.nCopies(21, card)) + "]}",
                "{\"subject\":\"Astro\",\"cards\":[{\"question\":\" \",\"answer\":\"a\"}]}",
                "{\"subject\":\"Astro\",\"cards\":[{\"question\":\"Q\",\"answer\":\"" + "x".repeat(2_001) + "\"}]}",
                "{\"subject\":\"Astro\",\"cards\":[{\"question\":\"Q\",\"answer\":true}]}",
                "{\"subject\":\"Astro\",\"cards\":[null]}",
                "{\"subject\":\"Astro\",\"cards\":[" + card + "],\"studies\":[{\"date\":\"2026-12-16\"}]}");

        for (String invalid : invalidRequests) {
            this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                            .content(invalid))
                    .andExpect(status().isBadRequest());
        }

        this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(valid))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.detail").value("Geração pelo Gemini Free desativada."));
    }

    @Test
    void protectsDataAndIsolatesAccounts() throws Exception {
        mockMvc.perform(get("/api/studies")).andExpect(status().isUnauthorized());

        String firstToken = registerAccount();
        String secondToken = registerAccount();
        String subject = "Private " + UUID.randomUUID();

        mockMvc.perform(post("/api/studies")
                        .header("Authorization", bearer(firstToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(studyPayload(LocalDate.now(), subject)))
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/studies")
                        .header("Authorization", bearer(secondToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void registersAndAuthenticatesAccounts() throws Exception {
        String email = UUID.randomUUID() + "@study.test";
        String password = "correct-horse-battery";
        String body = objectMapper.writeValueAsString(new AccountRequest(email, password));

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").isNotEmpty());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isForbidden());

        String code = verificationCode(email);
        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CodeRequest(email, code))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.refreshToken").isNotEmpty());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.refreshToken").isNotEmpty());

        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AccountRequest(email, "incorrect-password"))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void resendsVerificationAndRejectsInvalidAuthenticationRequests() throws Exception {
        String email = UUID.randomUUID() + "@study.test";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AccountRequest(email, "correct-horse-battery"))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/auth/resend-verification")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EmailRequest(email))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.objectMapper.writeValueAsString(new AccountRequest("not-an-email", "short"))))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.objectMapper.writeValueAsString(new CodeRequest("person@study.test", "123"))))
                .andExpect(status().isBadRequest());
    }

    @Test
    void refusalsHaveACodeAndKeepThePortugueseTextOfOlderApps() throws Exception {
        this.mockMvc.perform(post("/api/auth/register").header("Accept-Language", "en-US")
                        .with(request -> {
                            // Its own origin, so the limit shared by the other tests is not used up.
                            request.setRemoteAddr("192.0.2.10");
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(this.objectMapper.writeValueAsString(
                                new AccountRequest("not-an-email", "correct-horse-battery"))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.detail").value(containsString("deve ser um")));
    }

    @Test
    void wrongPasswordHasAStableCodeAndKeepsTheTextOfOlderApps() throws Exception {
        this.mockMvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .with(request -> {
                            request.setRemoteAddr("192.0.2.11");
                            return request;
                        })
                        .content(this.objectMapper.writeValueAsString(
                                new AccountRequest(UUID.randomUUID() + "@study.test", "incorrect-password"))))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"))
                .andExpect(jsonPath("$.detail").value("Email or password is incorrect."));
    }

    @Test
    void logoutRevokesRefreshToken() throws Exception {
        String email = UUID.randomUUID() + "@study.test";
        String session = registerAndVerify(email, "correct-horse-battery");
        String refreshToken = objectMapper.readTree(session).get("refreshToken").asText();

        mockMvc.perform(post("/api/auth/logout")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshRequest(refreshToken))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").isNotEmpty());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshRequest(refreshToken))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void rotatesRefreshTokensAndPasswordResetRevokesPreviousSessions() throws Exception {
        String email = UUID.randomUUID() + "@study.test";
        String password = "correct-horse-battery";
        String session = registerAndVerify(email, password);
        String refreshToken = objectMapper.readTree(session).get("refreshToken").asText();

        String refreshed = mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshRequest(refreshToken))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String nextRefreshToken = objectMapper.readTree(refreshed).get("refreshToken").asText();
        assertThat(nextRefreshToken).isNotEqualTo(refreshToken);

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshRequest(refreshToken))))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/auth/password/forgot")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new EmailRequest(email))))
                .andExpect(status().isOk());
        ArgumentCaptor<String> resetCode = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendPasswordResetCode(eq(email), resetCode.capture());
        String newPassword = "new-correct-horse-battery";

        mockMvc.perform(post("/api/auth/password/reset")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new ResetPasswordRequest(email, resetCode.getValue(), newPassword))))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/auth/refresh")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new RefreshRequest(nextRefreshToken))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AccountRequest(email, password))))
                .andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AccountRequest(email, newPassword))))
                .andExpect(status().isOk());
    }

    @Test
    void limitsVerificationCodeAttemptsAndKeepsAttemptCount() throws Exception {
        String email = UUID.randomUUID() + "@study.test";
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new AccountRequest(email, "correct-horse-battery"))))
                .andExpect(status().isCreated());
        String validCode = verificationCode(email);
        String wrongCode = "000000".equals(validCode) ? "000001" : "000000";

        for (int attempt = 0; attempt < 4; attempt++) {
            mockMvc.perform(post("/api/auth/verify-email")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(
                                    new CodeRequest(email, wrongCode))))
                    .andExpect(status().isBadRequest());
        }

        mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CodeRequest(email, validCode))))
                .andExpect(status().isOk());
    }

    @Test
    void removesUnownedLegacyRowsAndDropsGlobalReviewConstraint() {
        var dataSource = new DriverManagerDataSource("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        var jdbc = new JdbcTemplate(dataSource);
        Flyway.configure().dataSource(dataSource).target("1").load().migrate();
        String orphanStudyId = UUID.randomUUID().toString();
        String orphanScheduledId = UUID.randomUUID().toString();
        String orphanReviewId = UUID.randomUUID().toString();
        jdbc.update("""
                INSERT INTO study_entries
                (id, user_id, study_date, subject, subject_key, description, duration_minutes, session_count)
                VALUES (?, NULL, ?, 'Legacy', 'legacy', '', 25, 1)
                """, orphanStudyId, LocalDate.now());
        jdbc.update("""
                INSERT INTO scheduled_studies
                (id, user_id, study_date, subject, session_count, study_minutes, break_minutes)
                VALUES (?, NULL, ?, 'Legacy', 1, 25, 5)
                """, orphanScheduledId, LocalDate.now());
        jdbc.update("""
                INSERT INTO review_schedules
                (id, user_id, subject, subject_key, due_date, interval_index)
                VALUES (?, NULL, 'Legacy', 'legacy', ?, 0)
                """, orphanReviewId, LocalDate.now());
        jdbc.execute("""
                ALTER TABLE review_schedules
                ADD CONSTRAINT uq_legacy_review_subject UNIQUE (subject_key)
                """);

        Flyway.configure().dataSource(dataSource).load().migrate();

        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM study_entries WHERE id = ?", Integer.class, orphanStudyId))
                .isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM scheduled_studies WHERE id = ?",
                Integer.class, orphanScheduledId)).isZero();
        assertThat(jdbc.queryForObject(
                "SELECT COUNT(*) FROM review_schedules WHERE id = ?",
                Integer.class, orphanReviewId)).isZero();

        String firstOwner = UUID.randomUUID().toString();
        String secondOwner = UUID.randomUUID().toString();
        jdbc.update("INSERT INTO app_users (id, email, password_hash) VALUES (?, 'one@example.test', 'test'), (?, 'two@example.test', 'test')",
                firstOwner, secondOwner);
        jdbc.update("""
                INSERT INTO review_schedules
                (id, user_id, subject, subject_key, due_date, interval_index)
                VALUES (?, ?, 'Same subject', 'same subject', ?, 0)
                """, UUID.randomUUID().toString(), firstOwner, LocalDate.now());
        jdbc.update("""
                INSERT INTO review_schedules
                (id, user_id, subject, subject_key, due_date, interval_index)
                VALUES (?, ?, 'Same subject', 'same subject', ?, 0)
                """, UUID.randomUUID().toString(), secondOwner, LocalDate.now());
    }

    @Test
    void syncsNotionLinksOfASubjectKeepsThemOnRenameAndDeletesThemWithTheAccount() throws Exception {
        String token = this.bearer(this.registerAccount());
        String connectionId = UUID.randomUUID().toString();
        String linkId = UUID.randomUUID().toString();
        this.syncNotionLink(token, linkId, 0, "Biologia", connectionId, "Organelas").andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted[0].version").value(1));

        // Renaming the subject keeps the same link, now under the new name.
        this.syncNotionLink(token, linkId, 1, "Biologia celular", connectionId, "Organelas")
                .andExpect(status().isOk());
        assertThat(this.jdbcTemplate.queryForObject(
                "SELECT subject_key FROM subject_notion_sources WHERE id = ?", String.class, linkId))
                .isEqualTo("biologia celular");
        JsonNode download = this.objectMapper.readTree(this.mockMvc.perform(post("/api/sync")
                        .header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cursor\":0,\"changes\":[]}"))
                .andReturn().getResponse().getContentAsString());
        JsonNode last = download.path("changes").get(download.path("changes").size() - 1);
        assertThat(last.path("entityType").asText()).isEqualTo("SUBJECT_NOTION_SOURCE");
        assertThat(last.path("payload").path("subject").asText()).isEqualTo("Biologia celular");

        for (int page = 2; page <= 5; page++) {
            this.syncNotionLink(token, UUID.randomUUID().toString(), 0, " biologia CELULAR ", connectionId,
                    "Página " + page).andExpect(status().isOk());
        }

        // A sixth page in the same subject goes over the limit; another subject still accepts it.
        this.syncNotionLink(token, UUID.randomUUID().toString(), 0, "Biologia celular", connectionId, "Sexta")
                .andExpect(status().is4xxClientError());
        this.syncNotionLink(token, UUID.randomUUID().toString(), 0, "Química", connectionId, "Sexta")
                .andExpect(status().isOk());

        String extraField = """
                {"cursor":0,"changes":[{"changeId":"%s","entityType":"SUBJECT_NOTION_SOURCE","entityId":"%s",
                 "operation":"UPSERT","baseVersion":0,"payload":{"subject":"Física","connectionId":"%s",
                 "pageId":"%s","pageTitle":"Ondas","url":"https://example.test"}}]}
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), connectionId, UUID.randomUUID());
        String notUuid = """
                {"cursor":0,"changes":[{"changeId":"%s","entityType":"SUBJECT_NOTION_SOURCE","entityId":"%s",
                 "operation":"UPSERT","baseVersion":0,"payload":{"subject":"Física","connectionId":"%s",
                 "pageId":"pagina","pageTitle":"Ondas"}}]}
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), connectionId);
        String longTitle = """
                {"cursor":0,"changes":[{"changeId":"%s","entityType":"SUBJECT_NOTION_SOURCE","entityId":"%s",
                 "operation":"UPSERT","baseVersion":0,"payload":{"subject":"Física","connectionId":"%s",
                 "pageId":"%s","pageTitle":"%s"}}]}
                """.formatted(UUID.randomUUID(), UUID.randomUUID(), connectionId, UUID.randomUUID(), "x".repeat(201));

        for (String invalid : List.of(extraField, notUuid, longTitle)) {
            this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().is4xxClientError());
        }

        String unlink = """
                {"cursor":0,"changes":[{"changeId":"%s","entityType":"SUBJECT_NOTION_SOURCE","entityId":"%s",
                 "operation":"DELETE","baseVersion":2}]}
                """.formatted(UUID.randomUUID(), linkId);
        this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(unlink))
                .andExpect(status().isOk());
        assertThat(this.notionLinkCount(linkId)).isZero();

        String userId = this.jdbcTemplate.queryForObject(
                "SELECT user_id FROM subject_notion_sources FETCH FIRST 1 ROW ONLY", String.class);
        this.mockMvc.perform(delete("/api/account").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"password\":\"correct-horse-battery\"}"))
                .andExpect(status().isNoContent());
        assertThat(this.jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM subject_notion_sources WHERE user_id = ?", Integer.class, userId)).isZero();
    }

    @Test
    void aGeneratedCardKeepsItsNotionPageThroughSyncAndAHandEditClearsIt() throws Exception {
        String token = this.bearer(this.registerAccount());
        String pageId = UUID.randomUUID().toString();
        String card = """
                {"subject":"Astro","question":"Quantas luas?","answer":"Sete",%s}
                """;
        String source = "\"sourcePageId\":\"%s\",\"sourceEditedAt\":\"2026-12-20T08:30:00Z\"".formatted(pageId);

        for (String half : List.of("\"sourcePageId\":\"%s\"".formatted(pageId),
                "\"sourceEditedAt\":\"2026-12-20T08:30:00Z\"", "\"sourcePageId\":\"pagina\",\"sourceEditedAt\":\"2026-12-20T08:30:00Z\"")) {
            this.mockMvc.perform(post("/api/flashcards").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(card.formatted(half)))
                    .andExpect(status().isBadRequest());
        }

        String id = this.objectMapper.readTree(this.mockMvc.perform(post("/api/flashcards")
                        .header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(card.formatted(source)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourcePageId").value(pageId))
                .andReturn().getResponse().getContentAsString()).path("id").asText();

        JsonNode download = this.objectMapper.readTree(this.mockMvc.perform(post("/api/sync")
                        .header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cursor\":0,\"changes\":[]}"))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
        JsonNode payload = download.path("changes").get(0).path("payload");
        assertThat(payload.path("sourcePageId").asText()).isEqualTo(pageId);
        assertThat(Instant.parse(payload.path("sourceEditedAt").asText()))
                .isEqualTo(Instant.parse("2026-12-20T08:30:00Z"));

        // Another device edits the card by hand: the payload comes without a source and the server drops it.
        String edit = """
                {"cursor":%d,"changes":[{"changeId":"%s","entityType":"FLASHCARD","entityId":"%s",
                 "operation":"UPSERT","baseVersion":1,"payload":{"subject":"Astro","question":"Quantas luas?",
                 "answer":"Oito"}}]}
                """.formatted(download.path("cursor").asLong(), UUID.randomUUID(), id);
        this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content(edit))
                .andExpect(status().isOk());
        this.mockMvc.perform(get("/api/flashcards/{id}", id).header("Authorization", token))
                .andExpect(jsonPath("$.answer").value("Oito"))
                .andExpect(jsonPath("$.sourcePageId").doesNotExist())
                .andExpect(jsonPath("$.sourceEditedAt").doesNotExist());
    }

    @Test
    void pageStatusAndCardRefreshValidateInputAndNeverReachAnotherAccount() throws Exception {
        String token = this.bearer(this.registerAccount());
        String page = "{\"connectionId\":\"%s\",\"pageId\":\"%s\"}";
        String connectionId = UUID.randomUUID().toString();
        String pageId = UUID.randomUUID().toString();

        this.mockMvc.perform(post("/api/notion/pages/status").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pages\":[" + page.formatted(connectionId, pageId) + "]}"))
                .andExpect(status().isUnauthorized());
        String tooMany = String.join(",", Collections.nCopies(21, page.formatted(connectionId, pageId)));

        for (String invalid : List.of("{\"pages\":[]}", "{\"pages\":[" + tooMany + "]}",
                "{\"pages\":[" + page.formatted("conta", pageId) + "]}")) {
            this.mockMvc.perform(post("/api/notion/pages/status").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON).content(invalid))
                    .andExpect(status().isBadRequest());
        }

        // An account this person never connected, or one disconnected since, reads as a page without access.
        this.mockMvc.perform(post("/api/notion/pages/status").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"pages\":[" + page.formatted(connectionId, pageId) + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].pageId").value(pageId))
                .andExpect(jsonPath("$[0].available").value(false))
                .andExpect(jsonPath("$[0].lastEditedTime").doesNotExist());

        String cardId = UUID.randomUUID().toString();
        String refresh = """
                {"subject":"Astro","page":%s,"cards":[%s]}
                """;
        String oneCard = "{\"id\":\"%s\",\"question\":\"Quantas luas?\",\"answer\":\"Sete\"}".formatted(cardId);
        String twentyOne = String.join(",", IntStream.range(0, 21).mapToObj(index ->
                "{\"id\":\"%s\",\"question\":\"Q%d\",\"answer\":\"R\"}".formatted(UUID.randomUUID(), index)).toList());

        for (String cards : List.of("", twentyOne, oneCard + "," + oneCard,
                "{\"id\":\"cartao\",\"question\":\"Q\",\"answer\":\"R\"}")) {
            this.mockMvc.perform(post("/api/flashcards/refresh").header("Authorization", token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(refresh.formatted(page.formatted(connectionId, pageId), cards)))
                    .andExpect(status().isBadRequest());
        }

        this.mockMvc.perform(post("/api/flashcards/refresh").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refresh.formatted(page.formatted(connectionId, pageId), oneCard)))
                .andExpect(status().isNotFound());
    }

    @Test
    void studyGenerationAcceptsLinkedNotionPagesWithoutStudiesAndInParts() throws Exception {
        String route = "/api/flashcards/generate-from-studies";
        String token = this.bearer(this.registerAccount());
        String page = "{\"connectionId\":\"%s\",\"pageId\":\"%s\"}";
        String withPages = "{\"subject\":\"Astro\",\"studies\":[],\"notionPages\":[%s]}";
        String sixPages = String.join(",", Collections.nCopies(6,
                page.formatted(UUID.randomUUID(), UUID.randomUUID())));

        this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Astro\",\"studies\":[]}"))
                .andExpect(status().isBadRequest());
        this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(withPages.formatted(sixPages)))
                .andExpect(status().isBadRequest());
        this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(withPages.formatted(page.formatted("conta", UUID.randomUUID()))))
                .andExpect(status().isBadRequest());

        // A page of an account that is not connected is left out, so only the studies would count.
        this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(withPages.formatted(page.formatted(UUID.randomUUID(), UUID.randomUUID()))))
                .andExpect(status().isServiceUnavailable());
        this.generationInPartsValidatesThePartAndTheQuotaIsReadable(token);
    }

    private void generationInPartsValidatesThePartAndTheQuotaIsReadable(String token) throws Exception {
        String route = "/api/flashcards/generate-part";
        String body = """
                {"request":{"subject":"Astro","studies":[{"date":"2026-12-16","description":"Lumera tem sete luas.",
                 "durationMinutes":30,"sessionCount":1}]},"part":%d,"split":true}
                """;

        this.mockMvc.perform(post(route).contentType(MediaType.APPLICATION_JSON).content(body.formatted(1)))
                .andExpect(status().isUnauthorized());
        this.mockMvc.perform(get("/api/flashcards/generation-quota")).andExpect(status().isUnauthorized());

        for (String invalid : List.of(body.formatted(0), body.formatted(4),
                "{\"part\":1,\"split\":true}", "{\"request\":{\"subject\":\"Astro\",\"studies\":[]},\"part\":1}")) {
            this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                            .content(invalid))
                    .andExpect(status().isBadRequest());
        }

        // Gemini is not configured in the tests, so a valid part stops with a clear message.
        this.mockMvc.perform(post(route).header("Authorization", token).contentType(MediaType.APPLICATION_JSON)
                        .content(body.formatted(1)))
                .andExpect(status().isServiceUnavailable());
        // The size of the material is read without Gemini, so it answers even with Gemini off.
        this.mockMvc.perform(post("/api/flashcards/material-size").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"subject":"Astro","studies":[{"date":"2026-12-16","description":"Lumera tem sete luas.",
                                 "durationMinutes":30,"sessionCount":1}]}"""))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.estimatedCards").value(3))
                .andExpect(jsonPath("$.partCount").value(1));
        this.mockMvc.perform(post("/api/flashcards/material-size").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"subject\":\"Astro\",\"studies\":[]}"))
                .andExpect(status().isBadRequest());
        this.mockMvc.perform(get("/api/flashcards/generation-quota").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dailyLimit").value(10))
                .andExpect(jsonPath("$.remaining").isNumber());
    }

    private org.springframework.test.web.servlet.ResultActions syncNotionLink(
            String token, String linkId, long baseVersion, String subject, String connectionId, String title)
            throws Exception {
        String change = """
                {"cursor":0,"changes":[{"changeId":"%s","entityType":"SUBJECT_NOTION_SOURCE","entityId":"%s",
                 "operation":"UPSERT","baseVersion":%d,"payload":{"subject":"%s","connectionId":"%s",
                 "pageId":"%s","pageTitle":"%s"}}]}
                """.formatted(UUID.randomUUID(), linkId, baseVersion, subject, connectionId,
                UUID.nameUUIDFromBytes(linkId.getBytes()), title);
        return this.mockMvc.perform(post("/api/sync").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(change));
    }

    private int notionLinkCount(String linkId) {
        return this.jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM subject_notion_sources WHERE id = ?", Integer.class, linkId);
    }

    @Test
    void syncIsIdempotentAndRejectsStaleVersions() throws Exception {
        String token = registerAccount();
        String changeId = UUID.randomUUID().toString();
        String studyId = UUID.randomUUID().toString();
        String payload = """
                {"cursor":0,"changes":[{
                  "changeId":"%s","entityType":"STUDY","entityId":"%s",
                  "operation":"UPSERT","baseVersion":0,
                  "payload":{"date":"%s","subject":"Sync","description":"Offline",
                    "durationMinutes":25,"sessionCount":1}
                }]}
                """.formatted(changeId, studyId, LocalDate.now());

        mockMvc.perform(post("/api/sync")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted[0].version").value(1))
                .andExpect(jsonPath("$.changes[0].entityId").value(studyId));

        mockMvc.perform(post("/api/sync")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accepted[0].version").value(1));

        String staleChange = """
                {"cursor":1,"changes":[{
                  "changeId":"%s","entityType":"STUDY","entityId":"%s",
                  "operation":"DELETE","baseVersion":0
                }]}
                """.formatted(UUID.randomUUID(), studyId);
        mockMvc.perform(post("/api/sync")
                        .header("Authorization", bearer(token))
                        .contentType(MediaType.APPLICATION_JSON).content(staleChange))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.currentVersion").value(1))
                .andExpect(jsonPath("$.serverPayload.subject").value("Sync"));
    }

    private String studyPayload(LocalDate date, String subject) throws Exception {
        return objectMapper.writeValueAsString(
                new StudyRequestBody(date, subject, "Resumo", 25, 1));
    }

    private String registerAccount() throws Exception {
        return this.registerAccount("127.0.0.1");
    }

    // Registrations are limited by origin, and this class already uses almost all of the default one.
    private String registerAccount(String origin) throws Exception {
        String email = UUID.randomUUID() + "@study.test";
        return objectMapper.readTree(registerAndVerify(email, "correct-horse-battery", origin))
                .get("accessToken").asText();
    }

    private String registerAndVerify(String email, String password) throws Exception {
        return this.registerAndVerify(email, password, "127.0.0.1");
    }

    private String registerAndVerify(String email, String password, String origin) throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .with(request -> {
                            request.setRemoteAddr(origin);
                            return request;
                        })
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AccountRequest(email, password))))
                .andExpect(status().isCreated())
                .andReturn();
        return mockMvc.perform(post("/api/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(
                                new CodeRequest(email, verificationCode(email)))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
    }

    private String verificationCode(String email) {
        ArgumentCaptor<String> code = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendVerificationCode(eq(email), code.capture());
        return code.getValue();
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private record StudyRequestBody(
            LocalDate date, String subject, String description, int durationMinutes, int sessionCount) {}

    private record FlashcardRequest(String subject, java.util.List<String> studySummaries) {}

    private record AccountRequest(String email, String password) {}

    private record EmailRequest(String email) {}

    private record CodeRequest(String email, String code) {}

    private record ResetPasswordRequest(String email, String code, String newPassword) {}

    private record RefreshRequest(String refreshToken) {}
}
