package com.studyapp.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshAction;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshRequest;
import com.studyapp.backend.api.ApiModels.FlashcardRefreshResult;
import com.studyapp.backend.api.ApiModels.FlashcardToRefresh;
import com.studyapp.backend.api.ApiModels.NotionPageReference;
import com.studyapp.backend.api.ApiModels.NotionSource;
import com.studyapp.backend.security.JwtTokenService;
import com.studyapp.backend.service.GeminiFlashcardGenerator;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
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
    @Autowired private GeminiFlashcardGenerator geminiFlashcardGenerator;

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

    /** T42: a page that changed gets one call that keeps, corrects or removes each card. */
    @Test
    void refreshesCardsAgainstTheNewTextOfAPage() {
        var request = new FlashcardRefreshRequest("Catálogo fictício",
                new NotionPageReference(UUID.randomUUID().toString(), UUID.randomUUID().toString()),
                List.of(new FlashcardToRefresh(UUID.randomUUID().toString(), "Quantas luas tem Lumera?", "Sete"),
                        new FlashcardToRefresh(UUID.randomUUID().toString(), "Qual é a cor de Lumera?", "Azul"),
                        new FlashcardToRefresh(UUID.randomUUID().toString(), "Quantos anéis tem Lumera?", "Dois")));
        var page = new NotionSource("Lumera", "No catálogo fictício, Lumera tem oito luas e é azul. "
                + "O catálogo não registra anéis em Lumera.", request.page().pageId(), Instant.parse("2026-12-22T09:00:00Z"));

        var refresh = this.geminiFlashcardGenerator.refresh("conta-" + UUID.randomUUID(), request, page);

        assertThat(refresh.pageEditedAt()).isEqualTo(page.lastEditedTime());
        var byId = refresh.cards().stream().collect(java.util.stream.Collectors.toMap(FlashcardRefreshResult::id, card -> card));
        var moons = byId.get(request.cards().get(0).id());
        assertThat(moons).isNotNull();
        assertThat(moons.action()).isEqualTo(FlashcardRefreshAction.UPDATE);
        assertThat(moons.answer()).containsPattern("(?i)oito|8");
        assertThat(moons.wrongOptions()).hasSize(3);
        assertThat(byId.get(request.cards().get(1).id())).extracting(FlashcardRefreshResult::action)
                .isEqualTo(FlashcardRefreshAction.KEEP);
    }
}
