package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PreDestroy;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

@Component
@ConditionalOnProperty(name = "studyapp.mail.resend-enabled", havingValue = "true")
public class ResendAccountEmailSender implements AccountEmailSender {
    private static final Logger LOGGER = LoggerFactory.getLogger(ResendAccountEmailSender.class);
    private static final URI ENDPOINT = URI.create("https://api.resend.com/emails");
    private static final String FROM = "Study App <onboarding@resend.dev>";

    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final ResendEmailQuota resendEmailQuota;
    private final String apiKey;
    private final String testRecipient;
    private final URI endpoint;
    private final Duration timeout;

    @Autowired
    public ResendAccountEmailSender(ObjectMapper objectMapper,
            @Value("${studyapp.mail.resend-api-key}") String apiKey,
            @Value("${studyapp.mail.resend-test-recipient}") String testRecipient) {
        this(objectMapper, apiKey, testRecipient, ENDPOINT, Duration.ofSeconds(5), Clock.systemUTC(),
                HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
    }

    ResendAccountEmailSender(ObjectMapper objectMapper, String apiKey, String testRecipient,
            URI endpoint, Duration timeout, Clock clock, HttpClient httpClient) {

        if (!apiKey.matches("[A-Za-z0-9_-]+")) {
            throw new IllegalArgumentException("Configure uma chave de envio válida em RESEND_API_KEY.");
        }

        this.testRecipient = validateRecipient(testRecipient);
        this.objectMapper = objectMapper;
        this.apiKey = apiKey;
        this.endpoint = endpoint;
        this.timeout = timeout;
        this.resendEmailQuota = new ResendEmailQuota(clock);
        this.httpClient = httpClient;
    }

    @Override
    public void checkSendingLimit() {
        this.resendEmailQuota.check();
    }

    @Override
    public void sendVerificationCode(String email, String code) {
        this.send(email, AccountEmailMessage.VERIFICATION, code);
    }

    @Override
    public void sendPasswordResetCode(String email, String code) {
        this.send(email, AccountEmailMessage.PASSWORD_RESET, code);
    }

    private void send(String email, AccountEmailMessage accountEmailMessage, String code) {

        if (!this.testRecipient.equals(AuthenticationService.normalizeEmail(email))) {
            throw new DeliveryException();
        }

        try {
            // A limit reached after the account-independent check must not reveal a matching account.
            this.resendEmailQuota.reserve();
        } catch (SendingLimitException exception) {
            throw new DeliveryException();
        }

        try {
            HttpResponse<byte[]> response = this.exchange(this.request(accountEmailMessage, code));

            if (response.statusCode() == 429) {
                this.resendEmailQuota.pause(this.errorType(response.body()),
                        response.headers().firstValue("Retry-After").orElse(""));
                LOGGER.warn("Envio de e-mail pausado por limite do Resend Free.");
                throw new DeliveryException();
            }

            if (response.statusCode() != 200) {
                LOGGER.warn("Resend recusou o envio de e-mail (HTTP {}).", response.statusCode());
                throw new DeliveryException();
            }

            String id = this.readJson(response.body()).path("id").textValue();

            if (id == null || id.isBlank()) {
                throw new IOException();
            }
        } catch (IOException | ExecutionException | TimeoutException exception) {
            LOGGER.warn("Falha ao obter confirmação de envio do Resend.");
            throw new DeliveryException();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new DeliveryException();
        }
    }

    private HttpRequest request(AccountEmailMessage accountEmailMessage, String code) throws IOException {
        RequestLanguage requestLanguage = RequestLanguage.current();
        var body = Map.of("from", FROM, "to", List.of(this.testRecipient),
                "subject", accountEmailMessage.subject(requestLanguage),
                "text", accountEmailMessage.text(requestLanguage, code));
        return HttpRequest.newBuilder(this.endpoint)
                .header("Authorization", "Bearer " + this.apiKey)
                .header("Content-Type", "application/json")
                .header("User-Agent", "StudyApp")
                .header("Idempotency-Key", UUID.randomUUID().toString())
                .POST(HttpRequest.BodyPublishers.ofByteArray(this.objectMapper.writeValueAsBytes(body)))
                .build();
    }

    private HttpResponse<byte[]> exchange(HttpRequest request)
            throws ExecutionException, InterruptedException, TimeoutException {
        var pending = this.httpClient.sendAsync(request,
                HttpResponse.BodyHandlers.limiting(HttpResponse.BodyHandlers.ofByteArray(), 8_192));

        try {
            return pending.get(this.timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException | InterruptedException exception) {
            pending.cancel(true);
            throw exception;
        }
    }

    private JsonNode readJson(byte[] body) throws IOException {
        return this.objectMapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS).readTree(body);
    }

    private String errorType(byte[] body) {
        try {
            return this.readJson(body).path("name").asText("");
        } catch (IOException exception) {
            return "";
        }
    }

    private static String validateRecipient(String configuredRecipient) {
        String normalized = AuthenticationService.normalizeEmail(configuredRecipient);

        try {
            var address = new InternetAddress(normalized, true);
            address.validate();

            if (normalized.equals(address.getAddress()) && !address.isGroup()) {
                return normalized;
            }
        } catch (AddressException exception) {
            // The provider recipient is configuration data and should not appear in startup logs.
        }

        throw new IllegalArgumentException("Configure um único endereço válido em RESEND_TEST_RECIPIENT.");
    }

    @PreDestroy
    void close() {
        this.httpClient.shutdownNow();
    }
}
