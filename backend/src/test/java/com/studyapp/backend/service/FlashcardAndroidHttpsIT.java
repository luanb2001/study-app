package com.studyapp.backend.service;

import com.studyapp.backend.api.ApiModels.Flashcard;
import com.studyapp.backend.api.ApiModels.FlashcardGenerationRequest;
import jakarta.servlet.Filter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.nio.file.Files;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.DEFINED_PORT,
        properties = {"debug=false", "logging.level.org.springframework.web=INFO"})
@EnabledIfSystemProperty(named = "t21.https", matches = "true")
class FlashcardAndroidHttpsIT {
    private static final String ACCOUNT_ID = "t21-test-account";

    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private PasswordEncoder passwordEncoder;
    @MockitoBean private GeminiFlashcardGenerator geminiFlashcardGenerator;

    @Test
    void androidSendsBothInputsAndSynchronizesOnlyTheSelectedCards() throws Exception {
        String serial = System.getProperty("t21.emulator", "");
        String adb = System.getProperty("t21.adb", "adb");
        assertThat(serial).matches("emulator-[0-9]+");
        assertThat(this.jdbcTemplate.queryForObject("SELECT version()", String.class)).startsWith("PostgreSQL");
        this.jdbcTemplate.update("""
                INSERT INTO app_users (id, email, password_hash, email_verified) VALUES (?, ?, ?, TRUE)
                """, ACCOUNT_ID, "t21@example.test", this.passwordEncoder.encode("T21-synthetic-password"));

        var bySubject = new FlashcardGenerationRequest("Órbitas", List.of(), 10, List.of());
        var byText = new FlashcardGenerationRequest("Catálogo fictício", List.of("Lumera tem sete luas."), 10, List.of());
        var quota = new FlashcardGenerationException(FlashcardGenerationException.Reason.QUOTA, "Cota sintética.", 3);
        when(this.geminiFlashcardGenerator.generate(ACCOUNT_ID, bySubject)).thenThrow(quota).thenReturn(List.of(
                new Flashcard("Pergunta por assunto", "Resposta original"), new Flashcard("Descartar por assunto", "B")
        ));
        when(this.geminiFlashcardGenerator.generate(ACCOUNT_ID, byText)).thenReturn(List.of(
                new Flashcard("Pergunta por texto", "Sete luas"), new Flashcard("Descartar por texto", "D")
        ));

        var output = Files.createTempFile("t21-instrumentation-", ".txt");
        var instrumentation = new ProcessBuilder(adb, "-s", serial, "shell", "am", "instrument", "-w", "-r",
                "-e", "class", "com.example.myapplication.RemoteFlashcardGenerationUiTest", "-e", "t21Https", "true",
                "com.example.myapplication.test/androidx.test.runner.AndroidJUnitRunner")
                .redirectErrorStream(true).redirectOutput(output.toFile()).start();
        try {
            assertThat(instrumentation.waitFor(150, TimeUnit.SECONDS)).as("Android runner timed out").isTrue();
            String result = Files.readString(output);
            System.out.print(result);
            assertThat(instrumentation.exitValue()).isZero();
            assertThat(result).contains("OK (1 test)").doesNotContain("FAILURES!!!", "INSTRUMENTATION_FAILED");
        } finally {
            instrumentation.destroyForcibly();
            Files.deleteIfExists(output);
        }

        verify(this.geminiFlashcardGenerator, times(2)).generate(ACCOUNT_ID, bySubject);
        verify(this.geminiFlashcardGenerator).generate(ACCOUNT_ID, byText);
        verifyNoMoreInteractions(this.geminiFlashcardGenerator);

        List<String> saved = List.of();
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);

        do {
            saved = this.jdbcTemplate.queryForList("""
                    SELECT answer FROM flashcards WHERE user_id = ? ORDER BY answer
                    """, String.class, ACCOUNT_ID);

            if (saved.size() < 2) Thread.sleep(200);
        } while (saved.size() < 2 && System.nanoTime() < deadline);

        assertThat(saved).containsExactlyInAnyOrder("Resposta editada", "Sete luas");
    }

    @TestConfiguration
    static class SyntheticConnectionFailure {
        @Bean
        Filter truncateFirstGenerationResponse() {
            AtomicBoolean firstGeneration = new AtomicBoolean(true);
            return (request, response, chain) -> {
                var httpRequest = (HttpServletRequest) request;

                if (httpRequest.getRequestURI().equals("/api/flashcards/generate")
                        && firstGeneration.getAndSet(false)) {
                    var httpResponse = (HttpServletResponse) response;
                    httpResponse.setHeader(HttpHeaders.CONNECTION, "close");
                    httpResponse.setContentLength(100);
                    httpResponse.getOutputStream().write('[');
                    httpResponse.flushBuffer();
                } else {
                    chain.doFilter(request, response);
                }

            };
        }
    }
}
