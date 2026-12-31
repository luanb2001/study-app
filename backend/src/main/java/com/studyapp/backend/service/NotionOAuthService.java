package com.studyapp.backend.service;

import com.studyapp.backend.api.ApiModels.NotionAuthorizationResponse;
import com.studyapp.backend.api.ApiModels.NotionAuthorizationStatusResponse;
import com.studyapp.backend.api.ApiModels.NotionConnectionResponse;
import com.studyapp.backend.repository.NotionConnectionRepository;
import com.studyapp.backend.repository.NotionConnectionRepository.AuthorizationState;
import com.studyapp.backend.repository.NotionConnectionRepository.NotionConnection;
import com.studyapp.backend.service.NotionOAuthClient.OAuthToken;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

@Service
public class NotionOAuthService {
    static final int MAX_CONNECTIONS = 10;
    private static final Logger LOGGER = LoggerFactory.getLogger(NotionOAuthService.class);
    private static final String AUTHORIZATION_ENDPOINT = "https://api.notion.com/v1/oauth/authorize";
    private static final Duration STATE_LIFETIME = Duration.ofMinutes(10);

    private final NotionConnectionRepository notionConnectionRepository;
    private final NotionOAuthClient notionOAuthClient;
    private final NotionTokenCipher notionTokenCipher;
    private final TransactionTemplate transactionTemplate;
    private final String redirectUri;
    private final SecureRandom secureRandom = new SecureRandom();

    public NotionOAuthService(NotionConnectionRepository notionConnectionRepository,
            NotionOAuthClient notionOAuthClient,
            NotionTokenCipher notionTokenCipher,
            PlatformTransactionManager transactionManager,
            @Value("${studyapp.notion.redirect-uri:}") String redirectUri) {
        this.notionConnectionRepository = notionConnectionRepository;
        this.notionOAuthClient = notionOAuthClient;
        this.notionTokenCipher = notionTokenCipher;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.redirectUri = redirectUri;
    }

    public NotionAuthorizationResponse startAuthorization(String userId) {
        this.requireConfiguration();

        if (this.notionConnectionRepository.listConnections(userId).size() >= MAX_CONNECTIONS) {
            throw new IllegalArgumentException(
                    "Você já tem " + MAX_CONNECTIONS + " contas do Notion. Desconecte uma para adicionar outra.");
        }

        byte[] stateBytes = new byte[32];
        this.secureRandom.nextBytes(stateBytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(stateBytes);
        Instant now = Instant.now();
        this.transactionTemplate.executeWithoutResult(transaction ->
                this.notionConnectionRepository.createAuthorizationState(
                        this.hash(state), userId, now, now.plus(STATE_LIFETIME)));
        String authorizationUrl = AUTHORIZATION_ENDPOINT
                + "?client_id=" + this.encode(this.notionOAuthClient.clientId())
                + "&response_type=code&owner=user"
                + "&redirect_uri=" + this.encode(this.redirectUri)
                + "&state=" + this.encode(state);

        return new NotionAuthorizationResponse(authorizationUrl, state);
    }

    public String completeAuthorization(String code, String state, String authorizationError) {
        String stateHash = this.hash(state == null ? "" : state);
        String userId = this.notionConnectionRepository.authorizationStateUser(stateHash).orElse(null);

        // Claiming first makes every state single-use, including refusals and replayed callbacks.
        if (userId == null || !this.notionConnectionRepository.claimAuthorizationState(stateHash, Instant.now())) {
            return this.callbackPage(false);
        }

        if (authorizationError != null || code == null || code.isBlank()) {
            this.notionConnectionRepository.finishAuthorizationState(stateHash,
                    "access_denied".equals(authorizationError) ? "CANCELLED" : "FAILED", null);
            return this.callbackPage(false);
        }

        try {
            this.requireConfiguration();
            OAuthToken token = this.notionOAuthClient.exchangeCode(code, this.redirectUri);
            this.transactionTemplate.executeWithoutResult(transaction ->
                    this.notionConnectionRepository.finishAuthorizationState(stateHash, "CONNECTED",
                            this.saveConnection(userId, token)));
            return this.callbackPage(true);
        } catch (RuntimeException exception) {
            LOGGER.warn("Notion authorization failed: {}", exception.getClass().getSimpleName());
            this.notionConnectionRepository.finishAuthorizationState(stateHash, "FAILED", null);
            return this.callbackPage(false);
        }
    }

    public NotionAuthorizationStatusResponse authorizationStatus(String userId, String state) {
        AuthorizationState authorizationState = this.notionConnectionRepository
                .authorizationState(this.hash(state), userId)
                .orElseThrow(() -> new ResourceNotFoundException("Autorização do Notion não encontrada."));
        String status = authorizationState.status();
        boolean unfinished = status.equals("PENDING") || status.equals("PROCESSING");

        if (unfinished && !authorizationState.expiresAt().isAfter(Instant.now())) {
            status = "EXPIRED";
        }

        return new NotionAuthorizationStatusResponse(status, authorizationState.connectionId());
    }

    public List<NotionConnectionResponse> listConnections(String userId) {

        return this.notionConnectionRepository.listConnections(userId).stream()
                .map(connection -> new NotionConnectionResponse(connection.id(), connection.workspaceName(),
                        connection.ownerName(), connection.ownerEmail()))
                .toList();

    }

    public <T> T withAccessToken(String userId, String connectionId, Function<String, T> request) {
        NotionConnection connection = this.notionConnectionRepository.findConnection(userId, connectionId)
                .orElseThrow(this::notFound);

        try {
            return request.apply(this.notionTokenCipher.decrypt(connection.accessTokenCiphertext()));
        } catch (NotionUnauthorizedException exception) {
            return this.retryWithRenewedToken(userId, connection, request);
        }
    }

    public void disconnect(String userId, String connectionId) {
        NotionConnection removed = this.transactionTemplate.execute(transaction -> {
            NotionConnection connection = this.notionConnectionRepository
                    .findConnectionForUpdate(userId, connectionId).orElseThrow(this::notFound);
            this.notionConnectionRepository.deleteConnection(userId, connectionId);
            return connection;
        });

        // Another Study App account may hold the same Notion authorization. Revoking would disconnect it too.
        if (this.notionConnectionRepository.authorizationInUse(removed.botId())) {
            return;
        }

        try {
            this.notionOAuthClient.revoke(this.notionTokenCipher.decrypt(removed.accessTokenCiphertext()));
        } catch (NotionConnectionException exception) {
            LOGGER.warn("Notion token revocation failed after the local connection was removed.");
        }
    }

    private <T> T retryWithRenewedToken(String userId, NotionConnection rejected, Function<String, T> request) {
        String accessToken = this.transactionTemplate.execute(transaction -> this.renewToken(userId, rejected));

        try {
            return request.apply(accessToken);
        } catch (NotionUnauthorizedException exception) {
            throw new NotionReconnectRequiredException();
        }
    }

    private String renewToken(String userId, NotionConnection rejected) {
        // The row lock covers the rotation, so concurrent requests reuse the winner's token pair.
        NotionConnection current = this.notionConnectionRepository.findConnectionForUpdate(userId, rejected.id())
                .orElseThrow(this::notFound);

        if (!current.accessTokenCiphertext().equals(rejected.accessTokenCiphertext())) {
            return this.notionTokenCipher.decrypt(current.accessTokenCiphertext());
        }

        if (current.refreshTokenCiphertext() == null) {
            throw new NotionReconnectRequiredException();
        }

        OAuthToken renewed = this.notionOAuthClient.refresh(
                this.notionTokenCipher.decrypt(current.refreshTokenCiphertext()));
        String refreshTokenCiphertext = renewed.refreshToken().isBlank()
                ? current.refreshTokenCiphertext()
                : this.notionTokenCipher.encrypt(renewed.refreshToken());
        this.notionConnectionRepository.updateTokens(userId, current.id(),
                this.notionTokenCipher.encrypt(renewed.accessToken()), refreshTokenCiphertext);
        return renewed.accessToken();
    }

    private String saveConnection(String userId, OAuthToken token) {

        if (token.botId().isBlank() || token.workspaceId().isBlank()) {
            throw new NotionConnectionException();
        }

        return this.notionConnectionRepository.saveConnection(userId, new NotionConnection(
                UUID.randomUUID().toString(), this.notionTokenCipher.encrypt(token.accessToken()),
                token.refreshToken().isBlank() ? null : this.notionTokenCipher.encrypt(token.refreshToken()),
                token.botId(), token.workspaceId(), token.workspaceName(), token.ownerName(), token.ownerEmail()));
    }

    private void requireConfiguration() {

        if (!this.notionOAuthClient.isConfigured() || !this.notionTokenCipher.isConfigured()
                || this.redirectUri.isBlank()) {
            throw new NotionConnectionException();
        }

    }

    private ResourceNotFoundException notFound() {
        return new ResourceNotFoundException("Conexão do Notion não encontrada.");
    }

    private String callbackPage(boolean connected) {
        RequestLanguage language = RequestLanguage.current();
        String heading = switch (language) {
            case ENGLISH -> connected ? "Notion connected" : "Couldn’t connect to Notion";
            case PORTUGUESE -> connected ? "Notion conectado" : "Não foi possível conectar ao Notion";
            case SPANISH -> connected ? "Notion conectado" : "No se pudo conectar con Notion";
        };
        String detail = switch (language) {
            case ENGLISH -> connected ? "Go back to Study App to continue." : "Go back to Study App and try again if you like.";
            case PORTUGUESE -> connected
                    ? "Volte ao Study App para continuar."
                    : "Volte ao Study App e tente novamente se desejar.";
            case SPANISH -> connected
                    ? "Vuelve a Study App para continuar."
                    : "Vuelve a Study App e inténtalo de nuevo si quieres.";
        };

        return "<!doctype html><html lang=\"" + language.tag() + "\"><meta charset=\"utf-8\"><meta name=\"viewport\" "
                + "content=\"width=device-width,initial-scale=1\"><title>Study App</title><body>"
                + "<main><h1>" + heading + "</h1><p>" + detail + "</p></main></body></html>";
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
