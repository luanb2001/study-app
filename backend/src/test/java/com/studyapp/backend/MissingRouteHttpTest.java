package com.studyapp.backend;

import com.studyapp.backend.security.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Through a real server, a missing route goes to the error page. The app treats 401 as an expired session,
 * so a route the deployed server does not have yet must answer 404 and not sign the user out.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "spring.datasource.url=jdbc:h2:mem:missing-route")
class MissingRouteHttpTest {
    @LocalServerPort private int port;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private JwtTokenService jwtTokenService;

    @Test
    void missingRouteAnswersNotFoundToAnAuthenticatedAccountAndUnauthorizedWithoutOne() throws Exception {
        String token = PostgresTestAccount.createToken(this.jdbcTemplate, this.jwtTokenService, UUID.randomUUID().toString());

        assertThat(this.post("/api/rota-inexistente", token)).isEqualTo(404);
        // On a server without the route, the path matches /api/flashcards/{id}, which takes no POST.
        assertThat(this.post("/api/flashcards/rota-inexistente", token)).isEqualTo(405);
        assertThat(this.post("/api/rota-inexistente", null)).isEqualTo(401);
        assertThat(this.post("/api/flashcards", null)).isEqualTo(401);
    }

    private int post(String path, String authorization) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + this.port + path))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("{}"));

        if (authorization != null) {
            request.header("Authorization", authorization);
        }

        try (HttpClient client = HttpClient.newHttpClient()) {
            return client.send(request.build(), HttpResponse.BodyHandlers.discarding()).statusCode();
        }
    }
}
