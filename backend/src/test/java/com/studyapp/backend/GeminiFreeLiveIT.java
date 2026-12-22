package com.studyapp.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.security.JwtTokenService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:t20-live")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
@EnabledIfSystemProperty(named = "t20.live", matches = "true")
class GeminiFreeLiveIT {
    @Autowired private MockMvc mockMvc;
    @Autowired private ObjectMapper objectMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private JwtTokenService jwtTokenService;

    @Test
    void generatesFromSyntheticMaterialWithoutSaving() throws Exception {
        String token = PostgresTestAccount.createToken(this.jdbcTemplate, this.jwtTokenService, UUID.randomUUID().toString());
        var result = this.mockMvc.perform(post("/api/flashcards/generate").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"subject":"Catálogo fictício","studySummaries":["No catálogo fictício, Lumera tem sete luas."]}
                                """))
                .andExpect(status().isOk()).andReturn();

        JsonNode cards = this.objectMapper.readTree(result.getResponse().getContentAsByteArray());
        assertThat(cards.size()).isBetween(1, 3);
        assertThat(cards.toString()).containsIgnoringCase("Lumera").containsPattern("(?i)sete|7");
        this.mockMvc.perform(get("/api/flashcards").header("Authorization", token))
                .andExpect(status().isOk())
                .andExpect(response -> assertThat(this.objectMapper.readTree(response.getResponse().getContentAsByteArray()).size())
                        .isZero());
    }

    /** The wrong options of a question about a year must be years too. */
    @Test
    void completesWrongOptionsOfTheSameKindAsTheAnswer() throws Exception {
        String token = PostgresTestAccount.createToken(this.jdbcTemplate, this.jwtTokenService, UUID.randomUUID().toString());
        var result = this.mockMvc.perform(post("/api/flashcards/wrong-options").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"subject":"História","cards":[
                                  {"question":"Em que ano começou a Revolução Francesa?","answer":"1789"},
                                  {"question":"Qual organela produz ATP na célula?","answer":"Mitocôndria"}]}
                                """))
                .andExpect(status().isOk()).andReturn();

        JsonNode cards = this.objectMapper.readTree(result.getResponse().getContentAsByteArray());
        assertThat(cards.size()).isBetween(1, 2);

        for (JsonNode card : cards) {
            assertThat(card.path("wrongOptions").size()).isEqualTo(3);

            if (card.path("answer").asText().equals("1789")) {
                card.path("wrongOptions").forEach(option -> assertThat(option.asText()).matches("\\d{4}"));
            }

        }
    }
}
