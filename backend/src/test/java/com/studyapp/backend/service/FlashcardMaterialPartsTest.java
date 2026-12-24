package com.studyapp.backend.service;

import com.studyapp.backend.api.ApiModels.FlashcardStudyMetadata;
import com.studyapp.backend.api.ApiModels.NotionSource;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class FlashcardMaterialPartsTest {
    private static final String PAGE_ID = "11111111-1111-4111-8111-111111111111";
    private static final Instant EDITED = Instant.parse("2026-12-20T10:00:00Z");

    @Test
    void shortMaterialIsOnePartWithFewQuestions() {
        var study = this.study("Lumera tem sete luas.");

        var parts = FlashcardMaterialParts.split(List.of(study), List.of(this.page("Luas: são sete.")));

        assertThat(parts).hasSize(1);
        assertThat(parts.getFirst().studies()).containsExactly(study);
        assertThat(parts.getFirst().notionSources()).hasSize(1);
        // A short part is not stretched into many questions.
        assertThat(parts.getFirst().cardCount(20)).isEqualTo(3);
    }

    @Test
    void aLongPageIsCutAtItsHeadingsIntoAtMostThreePartsKeepingItsSource() {
        String content = IntStream.rangeClosed(1, 6)
                .mapToObj(section -> "## Seção " + section + "\n" + "Texto da seção %d. ".formatted(section).repeat(150))
                .reduce((first, second) -> first + "\n" + second)
                .orElseThrow();
        var page = this.page(content);

        var parts = FlashcardMaterialParts.split(List.of(), List.of(page));

        assertThat(parts).hasSize(FlashcardMaterialParts.MAX_PARTS);
        var sections = parts.stream().flatMap(part -> part.notionSources().stream()).toList();
        // Every section is somewhere, in order, starting at its heading, and still points to the page.
        assertThat(sections).hasSize(6);
        assertThat(sections).allSatisfy(section -> {
            assertThat(section.content()).startsWith(FlashcardMaterialParts.HEADING_MARK + "Seção ");
            assertThat(section.pageId()).isEqualTo(PAGE_ID);
            assertThat(section.lastEditedTime()).isEqualTo(EDITED);
        });
        assertThat(sections.getFirst().content()).startsWith("## Seção 1");
        assertThat(sections.getLast().content()).startsWith("## Seção 6");
        assertThat(parts).allSatisfy(part -> assertThat(part.cardCount(20)).isBetween(3, 20));
        // The same material always gives the same parts, so they can be asked for one at a time.
        assertThat(FlashcardMaterialParts.split(List.of(), List.of(page))).isEqualTo(parts);
    }

    @Test
    void textWithoutHeadingsIsCutAtItsLinesAndStudiesStayWhole() {
        String line = "Uma linha de texto sem títulos. ".repeat(10);
        String content = String.join("\n", java.util.Collections.nCopies(40, line));
        var study = this.study("Descrição de um estudo.");

        var parts = FlashcardMaterialParts.split(List.of(study), List.of(this.page(content)));

        assertThat(parts).hasSizeBetween(2, FlashcardMaterialParts.MAX_PARTS);
        assertThat(parts.getFirst().studies()).containsExactly(study);
        assertThat(parts.stream().flatMap(part -> part.notionSources().stream()))
                .allSatisfy(section -> assertThat(section.content().length())
                        .isLessThanOrEqualTo(FlashcardMaterialParts.PART_CHARACTERS));
        int total = parts.stream().mapToInt(FlashcardMaterialParts.Part::length).sum();
        assertThat(total).isGreaterThan(content.length() - 40);
    }

    @Test
    void oneLongParagraphIsCutAtItsSpacesAndHoldsAsManyQuestionsAsItsSize() {
        String paragraph = "Um fato sobre Lumera. ".repeat(500);

        var parts = FlashcardMaterialParts.split(List.of(), List.of(this.page(paragraph)));

        assertThat(parts).hasSize(FlashcardMaterialParts.MAX_PARTS);
        assertThat(parts.stream().flatMap(part -> part.notionSources().stream()))
                .allSatisfy(section -> assertThat(section.content()).startsWith("Um fato").endsWith("Lumera."));
        // Around one question every 250 characters: 11 000 characters hold far more than one call.
        assertThat(FlashcardMaterialParts.estimatedCards(List.of(), List.of(this.page(paragraph))))
                .isGreaterThan(40);
        assertThat(FlashcardMaterialParts.estimatedCards(List.of(this.study("Lumera tem sete luas.")), List.of()))
                .isEqualTo(3);
    }

    private FlashcardStudyMetadata study(String description) {
        return new FlashcardStudyMetadata(LocalDate.parse("2026-12-16"), description, 30, 1);
    }

    private NotionSource page(String content) {
        return new NotionSource("Página", content, PAGE_ID, EDITED);
    }
}
