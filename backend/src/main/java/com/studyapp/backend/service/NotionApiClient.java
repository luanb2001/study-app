package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.studyapp.backend.api.ApiModels.NotionPagePreview;
import com.studyapp.backend.api.ApiModels.NotionPageSummary;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Service
public class NotionApiClient {
    private static final URI API_BASE = URI.create("https://api.notion.com/v1/");
    private static final int MAX_SEARCH_RESULTS = 50;
    private static final int MAX_PAGE_TEXT_CHARACTERS = 5_000;
    private static final int MAX_BLOCKS_PER_PAGE = 500;
    private static final int MAX_BLOCK_REQUESTS_PER_PAGE = 30;
    private static final int MAX_BLOCK_DEPTH = 4;
    private static final long MINIMUM_REQUEST_INTERVAL_NANOS = TimeUnit.MILLISECONDS.toNanos(350);

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiVersion;
    private final URI apiBase;
    private final Duration timeout;
    private final Object rateLimitLock = new Object();
    private long lastRequestNanos;

    @Autowired
    public NotionApiClient(ObjectMapper objectMapper,
            @Value("${studyapp.notion.api-version:2026-12-01}") String apiVersion) {
        this(objectMapper, apiVersion, API_BASE, Duration.ofSeconds(10));
    }

    NotionApiClient(ObjectMapper objectMapper, String apiVersion, URI apiBase, Duration timeout) {
        this.objectMapper = objectMapper;
        this.apiVersion = apiVersion;
        this.apiBase = apiBase;
        this.timeout = timeout;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public List<NotionPageSummary> search(String accessToken, String query) {
        ObjectNode body = this.objectMapper.createObjectNode();
        body.put("page_size", MAX_SEARCH_RESULTS);
        body.set("filter", this.objectMapper.createObjectNode().put("property", "object").put("value", "page"));

        if (!query.isBlank()) {
            body.put("query", query);
        }

        JsonNode response = this.send(this.post(accessToken, "search", body.toString()));
        JsonNode results = response.path("results");
        List<NotionPageSummary> pages = new ArrayList<>();

        for (JsonNode result : results) {
            String pageId = result.path("id").asText("");

            if (pageId.isBlank()) {
                continue;
            }

            pages.add(new NotionPageSummary(
                    pageId,
                    this.pageTitle(result),
                    result.path("url").asText(""),
                    result.path("last_edited_time").asText("")));
        }

        return List.copyOf(pages);
    }

    public NotionPagePreview preview(String accessToken, String pageId) {
        JsonNode page = this.send(this.get(accessToken, "pages/" + UUID.fromString(pageId)));
        String title = this.pageTitle(page);
        ReadState readState = new ReadState();
        this.readChildren(accessToken, pageId, readState, 0);
        String content = readState.content.toString().strip();

        return new NotionPagePreview(pageId, title, page.path("url").asText(""), content,
                readState.truncated, this.lastEditedTime(page));
    }

    /**
     * When the page was last edited, without reading its text. Empty when the page is gone: removed, in the
     * trash, or no longer shared with the integration.
     */
    public Optional<Instant> lastEditedTime(String accessToken, String pageId) {
        HttpResponse<byte[]> response = this.exchange(this.get(accessToken, "pages/" + UUID.fromString(pageId)));

        if (response.statusCode() == 404 || response.statusCode() == 403) {
            return Optional.empty();
        }

        JsonNode page = this.read(response);

        if (page.path("archived").asBoolean(false) || page.path("in_trash").asBoolean(false)) {
            return Optional.empty();
        }

        return Optional.ofNullable(this.lastEditedTime(page));
    }

    private Instant lastEditedTime(JsonNode page) {
        try {
            return Instant.parse(page.path("last_edited_time").asText(""));
        } catch (DateTimeParseException exception) {
            return null;
        }
    }

    private void readChildren(String accessToken, String blockId, ReadState readState, int depth) {

        if (depth > MAX_BLOCK_DEPTH || readState.blockCount >= MAX_BLOCKS_PER_PAGE ||
                readState.requestCount >= MAX_BLOCK_REQUESTS_PER_PAGE) {
            readState.truncated = true;
            return;
        }

        if (readState.truncated || !readState.visited.add(blockId)) {
            return;
        }

        String cursor = null;
        boolean hasMore;

        do {
            String path = "blocks/" + blockId + "/children?page_size=100";

            if (cursor != null) {
                path += "&start_cursor=" + URLEncoder.encode(cursor, StandardCharsets.UTF_8);
            }

            readState.requestCount++;
            JsonNode response = this.send(this.get(accessToken, path));

            for (JsonNode block : response.path("results")) {
                readState.blockCount++;
                this.appendBlockText(block, readState);

                if (block.path("has_children").asBoolean() && !readState.truncated) {
                    this.readChildren(accessToken, block.path("id").asText(), readState, depth + 1);
                }

                if (readState.blockCount >= MAX_BLOCKS_PER_PAGE) {
                    readState.truncated = true;
                    break;
                }
            }

            hasMore = response.path("has_more").asBoolean();
            cursor = response.path("next_cursor").asText(null);
        } while (hasMore && cursor != null && !readState.truncated);
    }

    private void appendBlockText(JsonNode block, ReadState readState) {
        String type = block.path("type").asText("");
        JsonNode data = block.path(type);

        if (data.isMissingNode()) {
            return;
        }

        if (data.has("title") && data.path("title").isTextual()) {
            this.appendText(data.path("title").asText(), readState);
        }

        // Headings are marked so "all the content" can be generated section by section.
        if (type.startsWith("heading_") && !readState.truncated) {
            this.appendText(FlashcardMaterialParts.HEADING_MARK, readState);
        }

        this.appendRichText(data, readState);

        if (!readState.content.isEmpty() && !readState.truncated) {

            if (readState.content.length() >= MAX_PAGE_TEXT_CHARACTERS) {
                readState.truncated = true;
            } else {
                readState.content.append('\n');
            }
        }
    }

    private void appendRichText(JsonNode node, ReadState readState) {

        if (readState.truncated || node == null || node.isNull()) {
            return;
        }

        if (node.isObject()) {

            if (node.has("plain_text")) {
                this.appendText(node.path("plain_text").asText(), readState);
                return;
            }

            if (node.path("text").isObject() && node.path("text").has("content")) {
                this.appendText(node.path("text").path("content").asText(), readState);
                return;
            }

            node.elements().forEachRemaining(child -> this.appendRichText(child, readState));
            return;
        }

        if (node.isArray()) {
            node.elements().forEachRemaining(child -> this.appendRichText(child, readState));
        }
    }

    private void appendText(String value, ReadState readState) {

        if (value.isBlank()) {
            return;
        }

        int remaining = MAX_PAGE_TEXT_CHARACTERS - readState.content.length();

        if (value.length() > remaining) {
            readState.content.append(value, 0, Math.max(remaining, 0));
            readState.truncated = true;
            return;
        }

        readState.content.append(value);
    }

    private String pageTitle(JsonNode page) {

        if (page.path("title").isArray()) {
            return this.richTextValue(page.path("title"));
        }

        JsonNode properties = page.path("properties");
        var fields = properties.fields();

        while (fields.hasNext()) {
            JsonNode property = fields.next().getValue();

            if (property.path("type").asText().equals("title") || property.has("title")) {
                return this.richTextValue(property.path("title"));
            }
        }

        return page.path("title").asText("Página do Notion");
    }

    private String richTextValue(JsonNode richText) {
        StringBuilder value = new StringBuilder();
        this.appendRichText(richText, new ReadState(value));
        return value.toString();
    }

    private HttpRequest post(String accessToken, String path, String body) {
        return HttpRequest.newBuilder(this.apiBase.resolve(path))
                .timeout(this.timeout)
                .header("Authorization", "Bearer " + accessToken)
                .header("Notion-Version", this.apiVersion)
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
    }

    private HttpRequest get(String accessToken, String path) {
        return HttpRequest.newBuilder(this.apiBase.resolve(path))
                .timeout(this.timeout)
                .header("Authorization", "Bearer " + accessToken)
                .header("Notion-Version", this.apiVersion)
                .GET()
                .build();
    }

    private JsonNode send(HttpRequest request) {
        return this.read(this.exchange(request));
    }

    private JsonNode read(HttpResponse<byte[]> response) {

        if (response.statusCode() != 200) {
            throw new NotionConnectionException();
        }

        try {
            return this.objectMapper.readTree(response.body());
        } catch (IOException exception) {
            throw new NotionConnectionException();
        }
    }

    /** Sends one request after the rate limit; an expired authorization is reported before anything else. */
    private HttpResponse<byte[]> exchange(HttpRequest request) {
        try {
            this.awaitRateLimit();
            HttpResponse<byte[]> response = this.httpClient.send(request,
                    HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), 1_048_576));

            if (response.statusCode() == 401) {
                throw new NotionUnauthorizedException();
            }

            return response;
        } catch (IOException exception) {
            throw new NotionConnectionException();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new NotionConnectionException();
        }
    }

    private void awaitRateLimit() throws InterruptedException {
        synchronized (this.rateLimitLock) {
            long elapsed = System.nanoTime() - this.lastRequestNanos;
            long remaining = MINIMUM_REQUEST_INTERVAL_NANOS - elapsed;

            if (this.lastRequestNanos != 0 && remaining > 0) {
                TimeUnit.NANOSECONDS.sleep(remaining);
            }

            this.lastRequestNanos = System.nanoTime();
        }
    }

    private static final class ReadState {
        private final StringBuilder content;
        private final Set<String> visited = new HashSet<>();
        private int blockCount;
        private int requestCount;
        private boolean truncated;

        private ReadState() {
            this(new StringBuilder());
        }

        private ReadState(StringBuilder content) {
            this.content = content;
        }
    }
}
