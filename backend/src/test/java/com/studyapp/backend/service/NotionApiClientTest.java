package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class NotionApiClientTest {
    private static final String PAGE_ID = "1bd20df2-cc28-4bee-aef6-5dd9a9f62bb1";
    private static final String CHILD_BLOCK_ID = "ce824e1b-3a3a-48e2-b78c-fb44b943685c";
    private static final String TRASHED_PAGE_ID = "5f0c3f43-7e44-4b8a-9d3e-2b7ab0e3a111";
    private static final String MISSING_PAGE_ID = "5f0c3f43-7e44-4b8a-9d3e-2b7ab0e3a222";
    private static final String BROKEN_PAGE_ID = "5f0c3f43-7e44-4b8a-9d3e-2b7ab0e3a333";

    private final List<RecordedRequest> requests = new ArrayList<>();
    private HttpServer httpServer;
    private NotionApiClient notionApiClient;

    @BeforeEach
    void setup() throws IOException {
        this.httpServer = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        this.httpServer.createContext("/v1", exchange -> {
            this.recordRequest(exchange);
            this.handle(exchange);
        });
        this.httpServer.start();
        URI base = URI.create("http://127.0.0.1:" + this.httpServer.getAddress().getPort() + "/v1/");
        this.notionApiClient = new NotionApiClient(new ObjectMapper(), "2026-12-01", base,
                Duration.ofSeconds(3));
    }

    @AfterEach
    void cleanup() {
        this.httpServer.stop(0);
    }

    @Test
    void searchesAuthorizedTitlesAndReadsNestedPageText() {
        var pages = this.notionApiClient.search("notion-secret-test", "Álgebra");
        var preview = this.notionApiClient.preview("notion-secret-test", PAGE_ID);

        assertThat(pages).singleElement().satisfies(page -> {
            assertThat(page.pageId()).isEqualTo(PAGE_ID);
            assertThat(page.title()).isEqualTo("Álgebra");
            assertThat(page.url()).isEqualTo("https://www.notion.so/Algebra");
        });
        assertThat(preview.content()).contains("Uma equação preserva a igualdade.", "A operação inversa mantém o equilíbrio.");
        assertThat(preview.truncated()).isFalse();
        assertThat(preview.lastEditedTime()).isEqualTo(Instant.parse("2026-12-20T08:30:00Z"));
        assertThat(this.requests).hasSize(4);
        assertThat(this.requests).allSatisfy(request -> {
            assertThat(request.authorization()).isEqualTo("Bearer notion-secret-test");
            assertThat(request.notionVersion()).isEqualTo("2026-12-01");
        });
        assertThat(this.requests.getFirst().method()).isEqualTo("POST");
        assertThat(this.requests.getFirst().uri().getPath()).isEqualTo("/v1/search");
    }

    @Test
    void readsOnlyTheLastEditAndTellsAGonePageFromANotionFailure() {
        assertThat(this.notionApiClient.lastEditedTime("notion-secret-test", PAGE_ID))
                .contains(Instant.parse("2026-12-20T08:30:00Z"));
        assertThat(this.notionApiClient.lastEditedTime("notion-secret-test", TRASHED_PAGE_ID)).isEmpty();
        // Not shared with the integration, or removed: Notion answers 404.
        assertThat(this.notionApiClient.lastEditedTime("notion-secret-test", MISSING_PAGE_ID)).isEmpty();
        assertThatThrownBy(() -> this.notionApiClient.lastEditedTime("notion-secret-test", BROKEN_PAGE_ID))
                .isInstanceOf(NotionConnectionException.class);
        // The text of the pages was never read.
        assertThat(this.requests).noneMatch(request -> request.uri().getPath().contains("/blocks/"));
    }

    private void recordRequest(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        this.requests.add(new RecordedRequest(
                exchange.getRequestMethod(),
                exchange.getRequestURI(),
                exchange.getRequestHeaders().getFirst("Authorization"),
                exchange.getRequestHeaders().getFirst("Notion-Version"),
                body));
    }

    private void handle(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();

        if (path.endsWith("/search")) {
            this.reply(exchange, """
                    {"results":[{"object":"page","id":"%s","url":"https://www.notion.so/Algebra",
                    "last_edited_time":"2026-12-16T10:00:00.000Z","properties":{"Nome":{"type":"title",
                    "title":[{"plain_text":"Álgebra"}]}}}]}
                    """.formatted(PAGE_ID));
        } else if (path.endsWith("/pages/" + PAGE_ID)) {
            this.reply(exchange, """
                    {"id":"%s","url":"https://www.notion.so/Algebra","last_edited_time":"2026-12-20T08:30:00.000Z",
                    "properties":{"Nome":{"type":"title","title":[{"plain_text":"Álgebra"}]}}}
                    """.formatted(PAGE_ID));
        } else if (path.endsWith("/pages/" + TRASHED_PAGE_ID)) {
            this.reply(exchange, """
                    {"id":"%s","in_trash":true,"last_edited_time":"2026-12-20T08:30:00.000Z","properties":{}}
                    """.formatted(TRASHED_PAGE_ID));
        } else if (path.endsWith("/pages/" + BROKEN_PAGE_ID)) {
            this.reply(exchange, "{}", 500);
        } else if (path.endsWith("/blocks/" + PAGE_ID + "/children")) {
            this.reply(exchange, """
                    {"results":[{"id":"%s","type":"paragraph","has_children":false,"paragraph":{"rich_text":[
                    {"plain_text":"Uma equação preserva a igualdade."}]}},{"id":"%s","type":"toggle",
                    "has_children":true,"toggle":{"rich_text":[{"plain_text":"Exemplo"}]}}],"has_more":false}
                    """.formatted("8ae9149b-cc2c-4c5c-90e9-6c6b17d32cb9", CHILD_BLOCK_ID));
        } else if (path.endsWith("/blocks/" + CHILD_BLOCK_ID + "/children")) {
            this.reply(exchange, """
                    {"results":[{"id":"8ae9149b-cc2c-4c5c-90e9-6c6b17d32cb9","type":"bulleted_list_item",
                    "has_children":false,"bulleted_list_item":{"rich_text":[{"plain_text":"A operação inversa mantém o equilíbrio."}]}}],
                    "has_more":false}
                    """);
        } else {
            this.reply(exchange, "{}", 404);
        }
    }

    private void reply(HttpExchange exchange, String body) throws IOException {
        this.reply(exchange, body, 200);
    }

    private void reply(HttpExchange exchange, String body, int status) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private record RecordedRequest(String method, URI uri, String authorization, String notionVersion, String body) {}
}
