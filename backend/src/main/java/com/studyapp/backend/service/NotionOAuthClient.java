package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;

@Component
public class NotionOAuthClient {
    private static final URI API_BASE = URI.create("https://api.notion.com/v1/");

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String clientId;
    private final String clientSecret;
    private final String apiVersion;
    private final URI apiBase;

    @Autowired
    public NotionOAuthClient(ObjectMapper objectMapper,
            @Value("${studyapp.notion.client-id:}") String clientId,
            @Value("${studyapp.notion.client-secret:}") String clientSecret,
            @Value("${studyapp.notion.api-version:2026-12-01}") String apiVersion) {
        this(objectMapper, clientId, clientSecret, apiVersion, API_BASE);
    }

    NotionOAuthClient(ObjectMapper objectMapper, String clientId, String clientSecret, String apiVersion,
            URI apiBase) {
        this.apiBase = apiBase;
        this.objectMapper = objectMapper;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.apiVersion = apiVersion;
        this.httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    }

    public boolean isConfigured() {
        return !this.clientId.isBlank() && !this.clientSecret.isBlank();
    }

    public String clientId() {
        return this.clientId;
    }

    public OAuthToken exchangeCode(String code, String redirectUri) {
        ObjectNode body = this.objectMapper.createObjectNode()
                .put("grant_type", "authorization_code")
                .put("code", code)
                .put("redirect_uri", redirectUri);

        return this.token(body);
    }

    public OAuthToken refresh(String refreshToken) {
        return this.token(this.objectMapper.createObjectNode()
                .put("grant_type", "refresh_token")
                .put("refresh_token", refreshToken));
    }

    public void revoke(String accessToken) {
        this.send("oauth/revoke", this.objectMapper.createObjectNode().put("token", accessToken));
    }

    private OAuthToken token(ObjectNode body) {
        JsonNode response = this.send("oauth/token", body);
        JsonNode owner = response.path("owner").path("user");
        String accessToken = response.path("access_token").asText("");

        if (accessToken.isBlank()) {
            throw new NotionConnectionException();
        }

        return new OAuthToken(
                accessToken,
                response.path("refresh_token").asText(""),
                response.path("bot_id").asText(""),
                response.path("workspace_id").asText(""),
                response.path("workspace_name").asText(""),
                owner.path("name").asText(""),
                owner.path("person").path("email").asText(""));
    }

    private JsonNode send(String path, ObjectNode body) {
        try {
            String credentials = Base64.getEncoder().encodeToString(
                    (this.clientId + ":" + this.clientSecret).getBytes(StandardCharsets.UTF_8));
            HttpRequest request = HttpRequest.newBuilder(this.apiBase.resolve(path))
                    .timeout(Duration.ofSeconds(12))
                    .header("Authorization", "Basic " + credentials)
                    .header("Notion-Version", this.apiVersion)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(this.objectMapper.writeValueAsString(body)))
                    .build();
            HttpResponse<byte[]> response = this.httpClient.send(request,
                    HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), 1_048_576));

            if (response.statusCode() == 400 && this.isInvalidGrant(response.body())) {
                throw new NotionReconnectRequiredException();
            }

            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new NotionConnectionException();
            }

            return this.objectMapper.readTree(response.body());
        } catch (IOException exception) {
            throw new NotionConnectionException();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new NotionConnectionException();
        }
    }

    private boolean isInvalidGrant(byte[] body) throws IOException {
        JsonNode error = this.objectMapper.readTree(body);
        return "invalid_grant".equals(error.path("code").asText())
                || "invalid_grant".equals(error.path("error").asText());
    }

    public record OAuthToken(
            String accessToken,
            String refreshToken,
            String botId,
            String workspaceId,
            String workspaceName,
            String ownerName,
            String ownerEmail
    ) {
    }
}
