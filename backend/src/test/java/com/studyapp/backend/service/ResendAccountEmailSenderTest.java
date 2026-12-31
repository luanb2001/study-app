package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.repository.AuthenticationRepository;
import com.studyapp.backend.service.AccountEmailSender.DeliveryException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpsConfigurator;
import com.sun.net.httpserver.HttpsServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.web.servlet.MockMvc;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyStore;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

@SpringBootTest(properties = {
        "studyapp.mail.resend-enabled=true",
        "studyapp.gemini.free-enabled=false",
        "spring.datasource.url=${T05_DATABASE_URL:jdbc:h2:mem:studyapp-t22;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD:}",
        "logging.level.org.springframework.web=INFO",
        "logging.level.org.springframework.jdbc=INFO",
        "logging.level.org.springframework.security=INFO"
})
@AutoConfigureMockMvc
class ResendAccountEmailSenderTest {
    private static final String RECIPIENT = "owner@example.test";
    private static final String OTHER = "unknown@example.test";
    private static final String API_KEY = "re_synthetic_test_only";
    private static final String PASSWORD = "synthetic-old-password";
    private static final String NEW_PASSWORD = "synthetic-new-password";
    private static final String ACCEPTED = "{\"id\":\"b4dc692f-1ea1-4a8d-b6ba-387497517428\"}";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final AtomicReference<Instant> NOW = new AtomicReference<>(Instant.parse("2026-12-02T12:00:00Z"));
    private static final AtomicLong AUTH_TICKER = new AtomicLong();
    private static final CopyOnWriteArrayList<EmailRequest> REQUESTS = new CopyOnWriteArrayList<>();
    private static final AtomicReference<ProviderResponse> RESPONSE = new AtomicReference<>();
    private static final ExecutorService HTTP_THREADS = Executors.newVirtualThreadPerTaskExecutor();

    private static HttpsServer httpsServer;

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private AuthenticationRepository authenticationRepository;
    @Autowired private ApplicationContext applicationContext;
    @TestBean(methodName = "localResendSender", enforceOverride = true)
    private ResendAccountEmailSender resendAccountEmailSender;
    @TestBean(methodName = "testRateLimiter", enforceOverride = true)
    private AuthenticationRateLimiter authenticationRateLimiter;

    static ResendAccountEmailSender localResendSender() throws Exception {
        SSLContext tls = testTlsContext();
        httpsServer = HttpsServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        httpsServer.setHttpsConfigurator(new HttpsConfigurator(tls));
        httpsServer.setExecutor(HTTP_THREADS);
        httpsServer.createContext("/emails", ResendAccountEmailSenderTest::handleEmail);
        httpsServer.start();
        Clock clock = mock(Clock.class);
        when(clock.instant()).thenAnswer(invocation -> NOW.get());
        return new ResendAccountEmailSender(JSON, API_KEY, RECIPIENT,
                URI.create("https://127.0.0.1:" + httpsServer.getAddress().getPort() + "/emails"),
                Duration.ofSeconds(2), clock, HttpClient.newBuilder().sslContext(tls).build());
    }

    static AuthenticationRateLimiter testRateLimiter() {
        return new AuthenticationRateLimiter(AUTH_TICKER::get);
    }

    @BeforeEach
    void resetScenario() {
        this.jdbcTemplate.queryForList("SELECT id FROM app_users WHERE email = ?", String.class, RECIPIENT)
                .forEach(this.authenticationRepository::deleteAccount);
        NOW.updateAndGet(now -> now.plus(Duration.ofDays(40)));
        AUTH_TICKER.addAndGet(Duration.ofMinutes(15).toNanos());
        REQUESTS.clear();
        this.respond(200, ACCEPTED);
    }

    @AfterAll
    static void stopServer() {

        if (httpsServer != null) {
            httpsServer.stop(0);
        }

        HTTP_THREADS.shutdownNow();
    }

    @Test
    void registerResendVerifyAndRecoverThroughHttpsWithSingleUseCodes() throws Exception {
        assertThat(this.applicationContext.getBeansOfType(AccountEmailSender.class))
                .containsOnlyKeys("resendAccountEmailSender");
        assertThat(this.register(RECIPIENT.toUpperCase(Locale.ROOT)).getStatus()).isEqualTo(201);
        assertThat(this.login(PASSWORD).getStatus()).isEqualTo(403);
        assertThat(this.requestCode("/resend-verification", RECIPIENT).getStatus()).isEqualTo(200);
        assertThat(REQUESTS).hasSize(1);
        this.assertEmail(0, "Confirme seu e-mail no Study App");

        this.ageCode();
        assertThat(this.requestCode("/resend-verification", RECIPIENT).getStatus()).isEqualTo(200);
        String verificationCode = this.assertEmail(1, "Confirme seu e-mail no Study App");
        assertThat(this.existingCodeHash()).isNotEqualTo(verificationCode);
        assertThat(this.verifyEmail(verificationCode).getStatus()).isEqualTo(200);
        assertThat(this.verifyEmail(verificationCode).getStatus()).isEqualTo(400);

        assertThat(this.requestCode("/password/forgot", RECIPIENT).getStatus()).isEqualTo(200);
        String resetCode = this.assertEmail(2, "Redefina sua senha do Study App");
        assertThat(this.resetPassword(resetCode).getStatus()).isEqualTo(200);
        assertThat(this.resetPassword(resetCode).getStatus()).isEqualTo(400);
        assertThat(this.login(PASSWORD).getStatus()).isEqualTo(401);
        assertThat(this.login(NEW_PASSWORD).getStatus()).isEqualTo(200);
        assertThat(REQUESTS).hasSize(3).extracting(EmailRequest::idempotencyKey).doesNotHaveDuplicates();
    }

    @Test
    void refusedDeliveryRollsBackRegistrationAndLeavesAnEarlierResetCodeUsable() throws Exception {
        assertThat(this.register(OTHER).getStatus()).isEqualTo(201);
        assertThat(REQUESTS).isEmpty();
        this.respond(403, "{\"name\":\"validation_error\",\"message\":\"synthetic provider detail\"}");
        var refused = this.register(RECIPIENT);
        assertThat(refused.getStatus()).isEqualTo(201);
        assertThat(refused.getContentAsString()).isEqualTo(this.register(OTHER).getContentAsString());
        assertThat(REQUESTS).hasSize(1);
        assertThat(this.countAccounts()).isZero();

        this.respond(200, ACCEPTED);
        assertThat(this.register(RECIPIENT).getStatus()).isEqualTo(201);
        assertThat(this.verifyEmail(this.assertEmail(1, "Confirme seu e-mail no Study App")).getStatus()).isEqualTo(200);
        assertThat(this.requestCode("/password/forgot", RECIPIENT).getStatus()).isEqualTo(200);
        String validReset = this.assertEmail(2, "Redefina sua senha do Study App");
        String savedHash = this.existingCodeHash();
        this.ageCode();
        this.respond(503, "{\"message\":\"synthetic provider detail\"}");
        var failedReset = this.requestCode("/password/forgot", RECIPIENT);
        assertThat(failedReset.getStatus()).isEqualTo(200);
        assertThat(failedReset.getContentAsString())
                .isEqualTo(this.requestCode("/password/forgot", OTHER).getContentAsString());
        assertThat(REQUESTS).hasSize(4);
        assertThat(this.existingCodeHash()).isEqualTo(savedHash);
        assertThat(this.resetPassword(validReset).getStatus()).isEqualTo(200);
    }

    @Test
    void provider429RollsBackAndPausesCodeRequestsForEveryAddress() throws Exception {
        RESPONSE.set(new ProviderResponse(429, "{\"name\":\"rate_limit_exceeded\"}", Map.of("Retry-After", "8"), null));
        assertThat(this.register(RECIPIENT).getStatus()).isEqualTo(201);
        assertThat(this.countAccounts()).isZero();

        for (String path : new String[]{"/register", "/resend-verification", "/password/forgot"}) {
            var forOwner = this.auth(path, Map.of("email", RECIPIENT, "password", PASSWORD));
            var forOther = this.auth(path, Map.of("email", OTHER, "password", PASSWORD));
            assertThat(forOwner.getStatus()).isEqualTo(429);
            assertThat(forOther.getStatus()).isEqualTo(429);
            assertThat(forOwner.getHeader("Retry-After")).isEqualTo("8");
            assertThat(forOther.getHeader("Retry-After")).isEqualTo("8");
            assertThat(forOwner.getContentAsString()).contains("envio de códigos por e-mail")
                    .isEqualTo(forOther.getContentAsString());
        }

        assertThat(this.login(PASSWORD).getStatus()).isEqualTo(401);
        assertThat(REQUESTS).hasSize(1);
        NOW.updateAndGet(now -> now.plusSeconds(8));
        this.respond(200, ACCEPTED);
        assertThat(this.register(RECIPIENT).getStatus()).isEqualTo(201);
        assertThat(this.verifyEmail(this.assertEmail(1, "Confirme seu e-mail no Study App")).getStatus()).isEqualTo(200);
    }

    @Test
    void rejectsAmbiguousConfirmationsAndDoesNotFollowRedirectsOrRetry() {
        RESPONSE.set(new ProviderResponse(302, "", Map.of("Location", "/emails?redirect"), null));
        this.assertDeliveryFailure();

        for (String body : new String[]{"", "{", "{}", ACCEPTED + "{}", "x".repeat(8_193)}) {
            this.respond(200, body);
            this.assertDeliveryFailure();
        }

        assertThat(REQUESTS).hasSize(6);
    }

    @Test
    void timesOutEvenWhenProviderBeginsTheResponseThenStalls() {
        var finishBody = new CountDownLatch(1);
        RESPONSE.set(new ProviderResponse(200, ACCEPTED, Map.of(), finishBody));

        try {
            this.assertDeliveryFailure();
            assertThat(REQUESTS).hasSize(1);
        } finally {
            finishBody.countDown();
        }
    }

    private static SSLContext testTlsContext() throws Exception {
        Path directory = Files.createTempDirectory("studyapp-t22-tls-");
        Path keyStorePath = directory.resolve("provider.p12");
        char[] password = "only-for-local-provider-test".toCharArray();

        try {
            var keytool = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "keytool").toString(),
                    "-genkeypair", "-alias", "provider", "-keyalg", "EC", "-dname", "CN=127.0.0.1",
                    "-ext", "SAN=ip:127.0.0.1", "-validity", "1", "-storetype", "PKCS12",
                    "-keystore", keyStorePath.toString(), "-storepass", new String(password), "-noprompt")
                    .redirectErrorStream(true).start();

            if (!keytool.waitFor(15, TimeUnit.SECONDS)) {
                keytool.destroyForcibly();
                throw new IOException("keytool timed out while generating a loopback TLS certificate");
            }

            assertThat(keytool.exitValue()).isZero();
            KeyStore keyStore = KeyStore.getInstance(keyStorePath.toFile(), password);
            var keyManagers = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
            keyManagers.init(keyStore, password);
            var trustManagers = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
            trustManagers.init(keyStore);
            SSLContext tls = SSLContext.getInstance("TLS");
            tls.init(keyManagers.getKeyManagers(), trustManagers.getTrustManagers(), null);
            return tls;
        } finally {
            Files.deleteIfExists(keyStorePath);
            Files.deleteIfExists(directory);
        }
    }

    private static void handleEmail(HttpExchange exchange) throws IOException {
        try (exchange) {
            REQUESTS.add(new EmailRequest(exchange.getRequestMethod(), exchange.getRequestHeaders().getFirst("Authorization"),
                    exchange.getRequestHeaders().getFirst("Content-Type"), exchange.getRequestHeaders().getFirst("Idempotency-Key"),
                    JSON.readTree(exchange.getRequestBody())));
            ProviderResponse response = RESPONSE.get();
            response.headers().forEach(exchange.getResponseHeaders()::set);
            byte[] bytes = response.body().getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(response.status(), bytes.length);

            if (response.finishBody() != null) {
                exchange.getResponseBody().write(bytes, 0, 1);
                exchange.getResponseBody().flush();

                try {
                    response.finishBody().await(10, TimeUnit.SECONDS);
                } catch (InterruptedException exception) {
                    Thread.currentThread().interrupt();
                }

                exchange.getResponseBody().write(bytes, 1, bytes.length - 1);
            } else {
                exchange.getResponseBody().write(bytes);
            }

        }
    }

    private String assertEmail(int index, String subject) {
        var request = REQUESTS.get(index);
        assertThat(request.method()).isEqualTo("POST");
        assertThat(request.authorization()).isEqualTo("Bearer " + API_KEY);
        assertThat(request.contentType()).isEqualTo("application/json");
        assertThat(UUID.fromString(request.idempotencyKey())).isNotNull();
        assertThat(request.body().size()).isEqualTo(4);
        assertThat(request.body().path("from").asText()).isEqualTo("Study App <onboarding@resend.dev>");
        assertThat(request.body().path("to")).containsExactly(JSON.getNodeFactory().textNode(RECIPIENT));
        assertThat(request.body().path("subject").asText()).isEqualTo(subject);
        var matcher = Pattern.compile("é (\\d{6})\\. Ele vale por 15 minutos\\.")
                .matcher(request.body().path("text").asText());
        assertThat(matcher.find()).isTrue();
        return matcher.group(1);
    }

    private void respond(int status, String body) {
        RESPONSE.set(new ProviderResponse(status, body, Map.of(), null));
    }

    private void assertDeliveryFailure() {
        assertThatThrownBy(() -> this.resendAccountEmailSender.sendVerificationCode(RECIPIENT, "012345"))
                .isExactlyInstanceOf(DeliveryException.class).hasNoCause();
    }

    private void ageCode() {
        this.jdbcTemplate.update("""
                UPDATE auth_action_tokens SET created_at = ?
                WHERE user_id = (SELECT id FROM app_users WHERE email = ?)
                """, Timestamp.from(Instant.now().minusSeconds(61)), RECIPIENT);
    }

    private String existingCodeHash() {
        return this.jdbcTemplate.queryForObject("""
                SELECT t.token_hash FROM auth_action_tokens t JOIN app_users u ON t.user_id = u.id
                WHERE u.email = ?
                """, String.class, RECIPIENT);
    }

    private int countAccounts() {
        return this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM app_users WHERE email IN (?, ?)",
                Integer.class, RECIPIENT, OTHER);
    }

    private MockHttpServletResponse register(String email) throws Exception {
        return this.auth("/register", Map.of("email", email, "password", PASSWORD));
    }

    private MockHttpServletResponse verifyEmail(String code) throws Exception {
        return this.auth("/verify-email", Map.of("email", RECIPIENT, "code", code));
    }

    private MockHttpServletResponse login(String password) throws Exception {
        return this.auth("/login", Map.of("email", RECIPIENT, "password", password));
    }

    private MockHttpServletResponse requestCode(String path, String email) throws Exception {
        return this.auth(path, Map.of("email", email));
    }

    private MockHttpServletResponse resetPassword(String code) throws Exception {
        return this.auth("/password/reset", Map.of("email", RECIPIENT, "code", code, "newPassword", NEW_PASSWORD));
    }

    private MockHttpServletResponse auth(String path, Map<String, String> body) throws Exception {
        return this.mockMvc.perform(post("/api/auth" + path).contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsBytes(body))).andReturn().getResponse();
    }

    private record EmailRequest(String method, String authorization, String contentType, String idempotencyKey,
                                JsonNode body) {}

    private record ProviderResponse(int status, String body, Map<String, String> headers, CountDownLatch finishBody) {}
}
