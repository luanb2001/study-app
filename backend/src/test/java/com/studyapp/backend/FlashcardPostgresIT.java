package com.studyapp.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.studyapp.backend.domain.StoredFlashcard;
import com.studyapp.backend.security.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.util.DefaultUriBuilderFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

class FlashcardPostgresIT {
    private static final String PATH = "/api/flashcards";
    private static final Map<String, String> CARD = Map.of(
            "subject", "  Física  ", "question", " O que é energia? ", "answer", " Capacidade de realizar trabalho. ");
    private static final Map<String, String> EDITED = Map.of(
            "subject", "Química", "question", "O que é um mol?", "answer", "Uma unidade de quantidade de matéria.");

    @Test
    void isolatesEveryOperationAndPersistsChangesAcrossBackendRestart() {
        String ownerA = UUID.randomUUID().toString();
        String ownerB = UUID.randomUUID().toString();
        String tokenA;
        String tokenB;
        StoredFlashcard edited;
        StoredFlashcard other;
        StoredFlashcard removed;

        try (var backend = this.startBackend()) {
            var client = this.client(backend);
            tokenA = this.createToken(backend, ownerA);
            tokenB = this.createToken(backend, ownerB);
            UUID clientId = UUID.randomUUID();
            var created = this.request(client, POST, PATH, tokenA, Map.of(
                    "subject", CARD.get("subject"), "question", CARD.get("question"), "answer", CARD.get("answer"),
                    "userId", ownerB, "id", clientId), StoredFlashcard.class);
            assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            var cardA = created.getBody();
            assertThat(cardA).isEqualTo(new StoredFlashcard(
                    cardA.id(), "Física", "O que é energia?", "Capacidade de realizar trabalho."));
            assertThat(cardA.id()).isNotNull().isNotEqualTo(clientId);
            assertThat(created.getHeaders().getLocation()).hasToString(PATH + "/" + cardA.id());
            other = this.create(client, tokenB);

            var jdbcTemplate = backend.getBean(JdbcTemplate.class);
            assertThat(jdbcTemplate.queryForObject("SELECT user_id FROM flashcards WHERE id = ?",
                    String.class, cardA.id())).isEqualTo(ownerA);
            assertThat(this.list(client, tokenA, "")).containsExactly(cardA);
            assertThat(this.list(client, tokenB, "?subject={subject}", "  FÍSICA  ")).containsExactly(other);
            String cardPath = PATH + "/" + cardA.id();
            assertThat(this.request(client, GET, cardPath, tokenA, null, StoredFlashcard.class).getBody())
                    .isEqualTo(cardA);
            assertThat(this.request(client, GET, cardPath, tokenB, null, Void.class).getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(this.request(client, PUT, cardPath, tokenB, EDITED, Void.class).getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(this.request(client, DELETE, cardPath, tokenB, null, Void.class).getStatusCode())
                    .isEqualTo(HttpStatus.NOT_FOUND);
            assertThat(this.list(client, tokenA, "")).containsExactly(cardA);

            var updated = this.request(client, PUT, cardPath, tokenA, EDITED, StoredFlashcard.class);
            assertThat(updated.getStatusCode()).isEqualTo(HttpStatus.OK);
            edited = updated.getBody();
            assertThat(edited).isEqualTo(new StoredFlashcard(
                    cardA.id(), EDITED.get("subject"), EDITED.get("question"), EDITED.get("answer")));
            assertThat(this.list(client, tokenA, "?subject={subject}", "Física")).isEmpty();
            removed = this.create(client, tokenA);
            assertThat(this.request(client, DELETE, PATH + "/" + removed.id(), tokenA, null, Void.class)
                    .getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);
        }

        try (var restarted = this.startBackend()) {
            var client = this.client(restarted);
            assertThat(this.list(client, tokenA, "?subject={subject}", "QUÍMICA")).containsExactly(edited);
            assertThat(this.list(client, tokenA, "")).containsExactly(edited);
            assertThat(this.list(client, tokenB, "")).containsExactly(other);
            assertThat(this.request(client, GET, PATH + "/" + removed.id(), tokenA, null, Void.class)
                    .getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        }
    }

    /** V11: the page and the time of its last edit survive a restart with their exact instant (T42). */
    @Test
    void keepsTheNotionSourceOfAGeneratedCardAcrossRestart() {
        String owner = UUID.randomUUID().toString();
        String pageId = UUID.randomUUID().toString();
        java.time.Instant editedAt = java.time.Instant.parse("2026-12-20T08:30:00.123Z");
        String token;
        StoredFlashcard created;

        try (var backend = this.startBackend()) {
            var client = this.client(backend);
            token = this.createToken(backend, owner);
            var response = this.request(client, POST, PATH, token, Map.of(
                    "subject", "Biologia", "question", "Quantas membranas tem o núcleo?", "answer", "Duas",
                    "sourcePageId", pageId, "sourceEditedAt", editedAt.toString()), StoredFlashcard.class);
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
            created = response.getBody();
            assertThat(created.sourcePageId()).isEqualTo(pageId);
            assertThat(created.sourceEditedAt()).isEqualTo(editedAt);
        }

        try (var restarted = this.startBackend()) {
            var client = this.client(restarted);
            assertThat(this.list(client, token, "")).containsExactly(created);
            // A hand edit, without a source, clears it.
            var edited = this.request(client, PUT, PATH + "/" + created.id(), token, EDITED, StoredFlashcard.class);
            assertThat(edited.getBody().sourcePageId()).isNull();
            assertThat(edited.getBody().sourceEditedAt()).isNull();
        }
    }

    @Test
    void validatesEveryWritableFieldOnCreationAndUpdateAndRequiresAuthentication() {
        try (var backend = this.startBackend()) {
            var client = this.client(backend);
            var token = this.createToken(backend, UUID.randomUUID().toString());
            var existing = this.create(client, token);
            String cardPath = PATH + "/" + existing.id();
            var limits = Map.of("subject", 120, "question", 500, "answer", 2_000);

            for (var field : limits.entrySet()) {

                for (String invalid : List.of(" \t ", "a".repeat(field.getValue() + 1), "a" + (char) 0)) {
                    var body = new HashMap<>(CARD);
                    body.put(field.getKey(), invalid);
                    this.assertInvalidWrite(client, token, cardPath, body);
                }

                var missing = new HashMap<>(CARD);
                missing.remove(field.getKey());
                this.assertInvalidWrite(client, token, cardPath, missing);
            }

            assertThat(this.list(client, token, "")).containsExactly(existing);
            assertThat(this.request(client, GET, PATH + "/invalid", token, null, Void.class).getStatusCode())
                    .isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(this.request(client, GET, PATH + "?subject={subject}", token, null, Void.class, "  ")
                    .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            assertThat(this.request(client, GET, PATH + "?subject={subject}", token, null, Void.class, "a".repeat(121))
                    .getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
            String expandedSubject = "İ".repeat(120);
            var maximum = this.request(client, PUT, cardPath, token, Map.of(
                    "subject", expandedSubject, "question", "q".repeat(500), "answer", "a".repeat(2_000)),
                    StoredFlashcard.class);
            assertThat(maximum.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(this.list(client, token, "?subject={subject}", expandedSubject)).containsExactly(maximum.getBody());

            for (var method : List.of(POST, GET, PUT, DELETE)) {
                String path = method == POST ? PATH : cardPath;
                var body = method == POST || method == PUT ? CARD : null;
                assertThat(this.request(client, method, path, null, body, Void.class).getStatusCode())
                        .isEqualTo(HttpStatus.UNAUTHORIZED);
            }

            assertThat(this.request(client, GET, PATH, null, null, Void.class).getStatusCode())
                    .isEqualTo(HttpStatus.UNAUTHORIZED);
        }
    }

    @Test
    void restAndSyncShareEventsAndRejectEditsToAnAlreadyDeletedCard() {
        try (var backend = this.startBackend()) {
            var client = this.client(backend);
            String token = this.createToken(backend, UUID.randomUUID().toString());
            String other = this.createToken(backend, UUID.randomUUID().toString());
            var card = this.create(client, token);
            var download = Map.of("cursor", 0, "changes", List.of());
            var created = this.request(client, POST, "/api/sync", token, download, JsonNode.class).getBody();
            var event = created.path("changes").get(0);
            assertThat(event.path("entityId").asText()).isEqualTo(card.id().toString());
            assertThat(event.path("version").asLong()).isOne();
            assertThat(event.path("payload").path("question").asText()).isEqualTo(card.question());
            assertThat(this.request(client, POST, "/api/sync", other, download, JsonNode.class)
                    .getBody().path("changes").size()).isZero();

            var edit = new HashMap<String, Object>();
            edit.put("entityId", card.id());
            edit.put("changeId", UUID.randomUUID());
            edit.put("entityType", "FLASHCARD");
            edit.put("operation", "UPSERT");
            edit.put("baseVersion", 1);
            edit.put("payload", Map.of(
                    "subject", "  " + EDITED.get("subject") + "  ",
                    "question", "  " + EDITED.get("question") + "  ",
                    "answer", "  " + EDITED.get("answer") + "  "));
            var upload = Map.of("cursor", created.path("cursor").asLong(), "changes", List.of(edit));
            assertThat(this.request(client, POST, "/api/sync", token, upload, JsonNode.class)
                    .getBody().path("accepted").get(0).path("version").asLong()).isEqualTo(2);
            String path = PATH + "/" + card.id();
            assertThat(this.request(client, GET, path, token, null, StoredFlashcard.class).getBody())
                    .isEqualTo(new StoredFlashcard(card.id(), EDITED.get("subject"),
                            EDITED.get("question"), EDITED.get("answer")));
            assertThat(this.request(client, DELETE, path, token, null, Void.class).getStatusCode())
                    .isEqualTo(HttpStatus.NO_CONTENT);

            edit.put("baseVersion", 3);
            edit.put("changeId", UUID.randomUUID());
            var conflict = this.request(client, POST, "/api/sync", token, upload, JsonNode.class);
            assertThat(conflict.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);
            assertThat(conflict.getBody().path("serverOperation").asText()).isEqualTo("DELETE");
            assertThat(this.list(client, token, "")).isEmpty();
        }
    }

    private void assertInvalidWrite(TestRestTemplate client, String token, String cardPath, Object body) {
        assertThat(this.request(client, POST, PATH, token, body, Void.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(this.request(client, PUT, cardPath, token, body, Void.class).getStatusCode())
                .isEqualTo(HttpStatus.BAD_REQUEST);
    }

    private ConfigurableApplicationContext startBackend() {
        return new SpringApplicationBuilder(StudyAppBackendApplication.class).run(
                "--server.address=127.0.0.1", "--server.port=0",
                "--spring.datasource.url=" + System.getenv("T05_DATABASE_URL"),
                "--spring.datasource.username=studyapp_t05",
                "--spring.datasource.password=" + System.getenv("T05_DATABASE_PASSWORD"));
    }

    private TestRestTemplate client(ConfigurableApplicationContext backend) {
        int port = ((ServletWebServerApplicationContext) backend).getWebServer().getPort();
        var client = new TestRestTemplate();
        client.setUriTemplateHandler(new DefaultUriBuilderFactory("http://127.0.0.1:" + port));
        return client;
    }

    private String createToken(ConfigurableApplicationContext backend, String id) {
        return PostgresTestAccount.createToken(backend.getBean(JdbcTemplate.class),
                backend.getBean(JwtTokenService.class), id);
    }

    private StoredFlashcard create(TestRestTemplate client, String token) {
        var response = this.request(client, POST, PATH, token, CARD, StoredFlashcard.class);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        return response.getBody();
    }

    private StoredFlashcard[] list(TestRestTemplate client, String token, String filter, Object... variables) {
        var response = this.request(client, GET, PATH + filter, token, null, StoredFlashcard[].class, variables);
        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
        return response.getBody();
    }

    private <T> ResponseEntity<T> request(TestRestTemplate client, HttpMethod method, String path, String token,
            Object body, Class<T> responseType, Object... variables) {
        var headers = new HttpHeaders();

        if (token != null) {
            headers.set(HttpHeaders.AUTHORIZATION, token);
        }

        return client.exchange(path, method, new HttpEntity<>(body, headers), responseType, variables);
    }
}
