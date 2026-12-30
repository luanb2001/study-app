package com.studyapp.backend.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.NotionSource;
import com.studyapp.backend.repository.AuthenticationRepository;
import com.studyapp.backend.security.AccountPrincipal;
import com.studyapp.backend.security.JwtTokenService;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=${T05_DATABASE_URL:jdbc:h2:mem:studyapp-notion-test;DB_CLOSE_DELAY=-1}",
        "spring.datasource.username=studyapp_t05",
        "spring.datasource.password=${T05_DATABASE_PASSWORD:}",
        "studyapp.notion.redirect-uri=https://api.example.test/api/notion/oauth/callback",
        "studyapp.notion.token-encryption-key=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
})
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class NotionOAuthIntegrationTest {
    private static final String PAGE_ID = "1bd20df2-cc28-4bee-aef6-5dd9a9f62bb1";
    private static final FakeNotion NOTION = new FakeNotion();

    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private JwtTokenService jwtTokenService;
    @Autowired private AuthenticationRepository authenticationRepository;
    @Autowired private PlatformTransactionManager transactionManager;
    @MockitoBean private GeminiFlashcardGenerator geminiFlashcardGenerator;

    private Account first;
    private Account second;

    @BeforeEach
    void setup() {
        NOTION.reset();
        // Every test uses the same fake authorizations, so leftovers would look like other accounts sharing them.
        this.jdbcTemplate.update("DELETE FROM notion_connections");
        this.first = this.createAccount();
        this.second = this.createAccount();
    }

    @AfterAll
    static void stop() {
        NOTION.server.stop(0);
    }

    @Test
    void eachOperationUsesOnlyTheChosenConnection() throws Exception {
        String personal = this.connect(this.first, "pessoal");
        String college = this.connect(this.first, "faculdade");

        this.mockMvc.perform(this.authorized(get("/api/notion/connections"), this.first))
                .andExpect(status().isOk()).andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[?(@.id=='" + personal + "')].workspaceName").value("Workspace pessoal"))
                .andExpect(jsonPath("$[?(@.id=='" + college + "')].ownerEmail").value("faculdade@notion.test"))
                .andExpect(jsonPath("$[0].accessTokenCiphertext").doesNotExist());

        this.search(this.first, college).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Página faculdade"));
        this.search(this.first, personal).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Página pessoal"));
        this.preview(this.first, college).andExpect(status().isOk())
                // The heading mark that divides the page for generation is not shown in the app.
                .andExpect(jsonPath("$[0].content").value("Seção\nTexto faculdade"));

        NOTION.usedTokens.clear();
        this.generate(this.first, college).andExpect(status().isOk());
        ArgumentCaptor<List<NotionSource>> sources = ArgumentCaptor.captor();
        verify(this.geminiFlashcardGenerator).generate(eq(this.first.id()), any(), sources.capture());
        // The page stays with the source on the server, so a generated card can say where it came from.
        assertThat(sources.getValue()).singleElement().satisfies(source -> {
            assertThat(source.title()).isEqualTo("Página faculdade");
            assertThat(source.content()).isEqualTo("## Seção\nTexto faculdade");
            assertThat(source.pageId()).isNotBlank();
        });
        assertThat(NOTION.usedTokens).isNotEmpty().allMatch(token -> token.contains("faculdade"));
    }

    @Test
    void anotherAccountCannotUseOrRemoveTheConnection() throws Exception {
        String connection = this.connect(this.first, "pessoal");
        NOTION.usedTokens.clear();

        this.search(this.second, connection).andExpect(status().isNotFound());
        this.preview(this.second, connection).andExpect(status().isNotFound());
        this.generate(this.second, connection).andExpect(status().isNotFound());
        this.disconnect(this.second, connection).andExpect(status().isNotFound());
        this.mockMvc.perform(this.authorized(get("/api/notion/connections"), this.second))
                .andExpect(jsonPath("$.length()").value(0));
        this.mockMvc.perform(get("/api/notion/connections")).andExpect(status().isUnauthorized());
        this.mockMvc.perform(post("/api/notion/oauth/authorize")).andExpect(status().isUnauthorized());

        assertThat(NOTION.usedTokens).isEmpty();
        verifyNoInteractions(this.geminiFlashcardGenerator);
        this.search(this.first, connection).andExpect(status().isOk());
    }

    @Test
    void generationWithPagesRequiresAConnection() throws Exception {
        this.generate(this.first, null).andExpect(status().isBadRequest());
        verifyNoInteractions(this.geminiFlashcardGenerator);
    }

    @Test
    void stateBelongsToItsAccountAndWorksOnce() throws Exception {
        String state = this.authorize(this.first);
        this.authorizationStatus(this.first, state).andExpect(jsonPath("$.status").value("PENDING"));
        this.authorizationStatus(this.second, state).andExpect(status().isNotFound());

        this.callback("code", "pessoal", state).andExpect(content().string(org.hamcrest.Matchers.containsString("Notion conectado")));
        this.callback("code", "faculdade", state)
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Não foi possível")));
        this.callback("error", "access_denied", state).andExpect(status().isOk());

        assertThat(NOTION.exchanges.get()).isOne();
        this.authorizationStatus(this.first, state).andExpect(jsonPath("$.status").value("CONNECTED"))
                .andExpect(jsonPath("$.connectionId").isNotEmpty());
        assertThat(this.connectionCount(this.first)).isOne();
        assertThat(this.connectionCount(this.second)).isZero();
        assertThat(this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notion_oauth_states WHERE state_hash = ?",
                Integer.class, state)).isZero();
    }

    @Test
    void cancelledExpiredSupersededAndUnknownStatesNeverReachTheTokenEndpoint() throws Exception {
        String cancelled = this.authorize(this.first);
        this.callback("error", "access_denied", cancelled).andExpect(status().isOk());
        this.authorizationStatus(this.first, cancelled).andExpect(jsonPath("$.status").value("CANCELLED"));

        String superseded = this.authorize(this.first);
        String expired = this.authorize(this.first);
        this.jdbcTemplate.update("UPDATE notion_oauth_states SET expires_at = ? WHERE user_id = ? AND status = 'PENDING'",
                Timestamp.from(Instant.now().minusSeconds(1)), this.first.id());
        this.authorizationStatus(this.first, expired).andExpect(jsonPath("$.status").value("EXPIRED"));
        this.authorizationStatus(this.first, superseded).andExpect(status().isNotFound());

        this.callback("code", "pessoal", cancelled);
        this.callback("code", "pessoal", superseded);
        this.callback("code", "pessoal", expired);
        this.callback("code", "pessoal", "desconhecido");
        this.mockMvc.perform(get("/api/notion/oauth/callback")).andExpect(status().isOk());
        this.mockMvc.perform(get("/api/notion/oauth/callback").header("Accept-Language", "en-US"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Couldn’t connect to Notion")));

        assertThat(NOTION.exchanges.get()).isZero();
        assertThat(this.connectionCount(this.first)).isZero();
    }

    @Test
    void failedCodeExchangeIsReportedWithoutCreatingAConnection() throws Exception {
        String state = this.authorize(this.first);
        this.callback("code", "invalido", state).andExpect(status().isOk());
        this.authorizationStatus(this.first, state).andExpect(jsonPath("$.status").value("FAILED"));
        assertThat(this.connectionCount(this.first)).isZero();
    }

    @Test
    void reauthorizingKeepsTheConnectionIdAndTokensAreEncrypted() throws Exception {
        String original = this.connect(this.first, "pessoal");
        String renewed = this.connect(this.first, "pessoal");
        assertThat(renewed).isEqualTo(original);

        Map<String, Object> row = this.jdbcTemplate.queryForMap("SELECT * FROM notion_connections WHERE id = ?", original);
        assertThat(String.valueOf(row.get("access_token_ciphertext"))).isNotBlank();
        assertThat(row.values().toString()).doesNotContain("access-pessoal").doesNotContain("refresh-pessoal");
    }

    @Test
    void rotatesExpiredTokensAndReportsARevokedAuthorization() throws Exception {
        String connection = this.connect(this.first, "pessoal");

        for (int rotation = 1; rotation <= 2; rotation++) {
            NOTION.validAccessTokens.clear();
            this.search(this.first, connection).andExpect(status().isOk());
            assertThat(NOTION.refreshes.get()).isEqualTo(rotation);
        }

        NOTION.validAccessTokens.clear();
        NOTION.validRefreshTokens.clear();
        this.search(this.first, connection).andExpect(status().isConflict());

        assertThat(this.connect(this.first, "pessoal")).isEqualTo(connection);
        this.search(this.first, connection).andExpect(status().isOk());
    }

    @Test
    void concurrentRequestsShareASingleRotation() throws Exception {
        String connection = this.connect(this.first, "pessoal");
        NOTION.validAccessTokens.clear();
        // Both requests must be rejected with the old token before either can renew it.
        NOTION.rejections = new CyclicBarrier(2);

        try (var workers = Executors.newFixedThreadPool(2)) {
            var requests = List.of(
                    workers.submit(() -> this.search(this.first, connection).andReturn().getResponse().getStatus()),
                    workers.submit(() -> this.search(this.first, connection).andReturn().getResponse().getStatus()));

            for (var request : requests) {
                assertThat(request.get(20, TimeUnit.SECONDS)).isEqualTo(200);
            }

        }

        assertThat(NOTION.refreshes.get()).isOne();
    }

    @Test
    void disconnectsOneConnectionAndRevokesOnlyWhenNobodyElseUsesIt() throws Exception {
        String personal = this.connect(this.first, "pessoal");
        String college = this.connect(this.first, "faculdade");
        String shared = this.connect(this.second, "pessoal");

        this.disconnect(this.first, personal).andExpect(status().isNoContent());
        assertThat(NOTION.revoked).isEmpty();
        this.search(this.first, personal).andExpect(status().isNotFound());
        this.search(this.first, college).andExpect(status().isOk());
        this.search(this.second, shared).andExpect(status().isOk());

        this.disconnect(this.second, shared).andExpect(status().isNoContent());
        assertThat(NOTION.revoked).singleElement().asString().contains("pessoal");
    }

    @Test
    void limitsConnectionsPerAccount() throws Exception {

        for (int index = 0; index < NotionOAuthService.MAX_CONNECTIONS; index++) {
            this.connect(this.first, "w" + index);
        }

        this.mockMvc.perform(this.authorized(post("/api/notion/oauth/authorize"), this.first))
                .andExpect(status().isBadRequest());
    }

    @Test
    void deletingTheAccountRemovesOnlyItsConnectionsAndStates() throws Exception {
        this.connect(this.first, "pessoal");
        this.connect(this.first, "faculdade");
        this.authorize(this.first);
        this.connect(this.second, "pessoal");

        new TransactionTemplate(this.transactionManager).executeWithoutResult(
                transaction -> this.authenticationRepository.deleteAccount(this.first.id()));

        assertThat(this.connectionCount(this.first)).isZero();
        assertThat(this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notion_oauth_states WHERE user_id = ?",
                Integer.class, this.first.id())).isZero();
        assertThat(this.connectionCount(this.second)).isOne();
    }

    private Account createAccount() {
        String id = UUID.randomUUID().toString();
        String email = id + "@example.test";
        this.jdbcTemplate.update("""
                INSERT INTO app_users (id, email, password_hash, email_verified) VALUES (?, ?, 'test', TRUE)
                """, id, email);
        return new Account(id, "Bearer " + this.jwtTokenService.createToken(new AccountPrincipal(id, email)));
    }

    private String connect(Account account, String workspace) throws Exception {
        String state = this.authorize(account);
        this.callback("code", workspace, state).andExpect(status().isOk());
        JsonNode result = this.json(this.authorizationStatus(account, state).andExpect(status().isOk()));
        assertThat(result.path("status").asText()).isEqualTo("CONNECTED");
        return result.path("connectionId").asText();
    }

    private String authorize(Account account) throws Exception {
        JsonNode response = this.json(this.mockMvc.perform(
                this.authorized(post("/api/notion/oauth/authorize"), account)).andExpect(status().isOk()));
        String state = response.path("state").asText();
        assertThat(response.path("authorizationUrl").asText())
                .startsWith("https://api.notion.com/v1/oauth/authorize?client_id=client-test")
                .contains("redirect_uri=https%3A%2F%2Fapi.example.test%2Fapi%2Fnotion%2Foauth%2Fcallback")
                .endsWith("&state=" + state).doesNotContain("secret-test");
        return state;
    }

    private ResultActions callback(String parameter, String value, String state) throws Exception {
        return this.mockMvc.perform(get("/api/notion/oauth/callback").param(parameter, value).param("state", state));
    }

    private ResultActions authorizationStatus(Account account, String state) throws Exception {
        return this.mockMvc.perform(this.authorized(get("/api/notion/oauth/status").param("state", state), account));
    }

    private ResultActions search(Account account, String connectionId) throws Exception {
        return this.postJson(account, "/api/notion/pages/search", Map.of("connectionId", connectionId, "query", ""));
    }

    private ResultActions preview(Account account, String connectionId) throws Exception {
        return this.postJson(account, "/api/notion/pages/preview",
                Map.of("connectionId", connectionId, "pageIds", List.of(PAGE_ID)));
    }

    private ResultActions generate(Account account, String connectionId) throws Exception {
        Map<String, Object> body = new HashMap<>();
        body.put("subject", "Biologia");
        body.put("studies", List.of(Map.of("date", "2026-12-16", "description", "Células.",
                "durationMinutes", 25, "sessionCount", 1)));
        body.put("notionConnectionId", connectionId);
        body.put("notionPageIds", List.of(PAGE_ID));
        return this.postJson(account, "/api/flashcards/generate-from-studies", body);
    }

    private ResultActions disconnect(Account account, String connectionId) throws Exception {
        return this.mockMvc.perform(this.authorized(delete("/api/notion/connections/" + connectionId), account));
    }

    private ResultActions postJson(Account account, String path, Object body) throws Exception {
        return this.mockMvc.perform(this.authorized(post(path), account).contentType("application/json")
                .content(this.objectMapper.writeValueAsBytes(body)));
    }

    private MockHttpServletRequestBuilder authorized(MockHttpServletRequestBuilder request, Account account) {
        return request.header("Authorization", account.bearer());
    }

    private JsonNode json(ResultActions result) throws Exception {
        return this.objectMapper.readTree(result.andReturn().getResponse().getContentAsByteArray());
    }

    private int connectionCount(Account account) {
        return this.jdbcTemplate.queryForObject("SELECT COUNT(*) FROM notion_connections WHERE user_id = ?",
                Integer.class, account.id());
    }

    private record Account(String id, String bearer) {}

    @TestConfiguration
    static class FakeNotionConfiguration {
        @Bean
        @Primary
        NotionApiClient fakeNotionApiClient(ObjectMapper objectMapper) {
            return new NotionApiClient(objectMapper, "2026-12-01", NOTION.base(), Duration.ofSeconds(10));
        }

        @Bean
        @Primary
        NotionOAuthClient fakeNotionOAuthClient(ObjectMapper objectMapper) {
            return new NotionOAuthClient(objectMapper, "client-test", "secret-test", "2026-12-01", NOTION.base());
        }
    }

    /** Issues rotating tokens for a workspace named by the authorization code. */
    private static final class FakeNotion {
        private final ObjectMapper objectMapper = new ObjectMapper();
        private final HttpServer server;
        private final Set<String> validAccessTokens = ConcurrentHashMap.newKeySet();
        private final Set<String> validRefreshTokens = ConcurrentHashMap.newKeySet();
        private final List<String> usedTokens = new CopyOnWriteArrayList<>();
        private final List<String> revoked = new CopyOnWriteArrayList<>();
        private final AtomicInteger exchanges = new AtomicInteger();
        private final AtomicInteger refreshes = new AtomicInteger();
        private final AtomicInteger sequence = new AtomicInteger();
        private volatile CyclicBarrier rejections;

        private FakeNotion() {
            try {
                this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            } catch (IOException exception) {
                throw new IllegalStateException(exception);
            }

            this.server.setExecutor(Executors.newCachedThreadPool(task -> Thread.ofPlatform().daemon().unstarted(task)));
            this.server.createContext("/v1/", this::handle);
            this.server.start();
        }

        private URI base() {
            return URI.create("http://127.0.0.1:" + this.server.getAddress().getPort() + "/v1/");
        }

        private void reset() {
            this.validAccessTokens.clear();
            this.validRefreshTokens.clear();
            this.usedTokens.clear();
            this.revoked.clear();
            this.exchanges.set(0);
            this.refreshes.set(0);
            this.rejections = null;
        }

        private void handle(HttpExchange exchange) throws IOException {
            String path = exchange.getRequestURI().getPath();
            JsonNode body = this.objectMapper.readTree(exchange.getRequestBody().readAllBytes());
            String authorization = exchange.getRequestHeaders().getFirst("Authorization");

            if (path.startsWith("/v1/oauth/")) {
                String expected = "Basic " + Base64.getEncoder().encodeToString(
                        "client-test:secret-test".getBytes(StandardCharsets.UTF_8));

                if (!expected.equals(authorization)) {
                    this.reply(exchange, 401, "{\"code\":\"invalid_client\"}");
                } else if (path.endsWith("/revoke")) {
                    this.revoked.add(body.path("token").asText());
                    this.reply(exchange, 200, "{}");
                } else {
                    this.token(exchange, body);
                }

                return;
            }

            String accessToken = authorization.substring("Bearer ".length());

            if (!this.validAccessTokens.contains(accessToken)) {
                this.awaitOtherRejection();
                this.reply(exchange, 401, "{\"code\":\"unauthorized\"}");
                return;
            }

            this.usedTokens.add(accessToken);
            String workspace = accessToken.split("-")[1];
            String page = """
                    {"id":"%s","url":"https://notion.so/p","properties":{"Nome":{"type":"title",
                    "title":[{"plain_text":"Página %s"}]}}}""".formatted(PAGE_ID, workspace);

            if (path.endsWith("/search")) {
                this.reply(exchange, 200, "{\"results\":[" + page + "]}");
            } else if (path.endsWith("/children")) {
                this.reply(exchange, 200, """
                        {"results":[{"id":"h","type":"heading_2","has_children":false,"heading_2":{"rich_text":[
                        {"plain_text":"Seção"}]}},{"id":"b","type":"paragraph","has_children":false,"paragraph":{
                        "rich_text":[{"plain_text":"Texto %s"}]}}],"has_more":false}""".formatted(workspace));
            } else {
                this.reply(exchange, 200, page);
            }
        }

        private void token(HttpExchange exchange, JsonNode body) throws IOException {
            boolean refresh = body.path("grant_type").asText().equals("refresh_token");
            String workspace;

            if (refresh) {
                this.refreshes.incrementAndGet();
                String refreshToken = body.path("refresh_token").asText();

                // Each refresh token works once, as with Notion's rotation.
                if (!this.validRefreshTokens.remove(refreshToken)) {
                    this.reply(exchange, 400, "{\"code\":\"invalid_grant\"}");
                    return;
                }

                workspace = refreshToken.split("-")[1];
            } else {
                this.exchanges.incrementAndGet();
                workspace = body.path("code").asText();

                if (workspace.equals("invalido")) {
                    this.reply(exchange, 400, "{\"code\":\"invalid_grant\"}");
                    return;
                }
            }

            int number = this.sequence.incrementAndGet();
            String accessToken = "access-" + workspace + "-" + number;
            String refreshToken = "refresh-" + workspace + "-" + number;
            this.validAccessTokens.add(accessToken);
            this.validRefreshTokens.add(refreshToken);
            this.reply(exchange, 200, """
                    {"access_token":"%s","refresh_token":"%s","bot_id":"bot-%s","workspace_id":"ws-%s",
                    "workspace_name":"Workspace %s","workspace_icon":null,"owner":{"type":"user",
                    "user":{"name":null,"person":{"email":"%s@notion.test"}}}}"""
                    .formatted(accessToken, refreshToken, workspace, workspace, workspace, workspace));
        }

        private void awaitOtherRejection() {
            CyclicBarrier barrier = this.rejections;

            if (barrier == null) {
                return;
            }

            try {
                barrier.await(10, TimeUnit.SECONDS);
            } catch (Exception exception) {
                throw new IllegalStateException(exception);
            }
        }

        private void reply(HttpExchange exchange, int status, String body) throws IOException {
            byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        }
    }
}
