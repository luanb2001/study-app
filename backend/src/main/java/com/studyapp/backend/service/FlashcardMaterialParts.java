package com.studyapp.backend.service;

import com.studyapp.backend.api.ApiModels.FlashcardStudyMetadata;
import com.studyapp.backend.api.ApiModels.NotionSource;

import static com.studyapp.backend.api.ApiModels.MAX_GENERATED_FLASHCARDS;

import java.util.ArrayList;
import java.util.List;

/**
 * Splits the material of a subject into at most [MAX_PARTS] parts of similar size, so "all the content" is
 * generated part by part, each part getting its own questions. Studies stay whole; a Notion page is cut at its
 * headings, and a section still too long at its lines. The same material always gives the same parts, so the
 * app can ask for them one at a time.
 */
final class FlashcardMaterialParts {
    static final int MAX_PARTS = 3;
    /** Material up to this size is one part; each step above it adds a part, up to [MAX_PARTS]. */
    static final int PART_CHARACTERS = 4_000;
    static final String HEADING_MARK = "## ";
    private static final int CHARACTERS_PER_CARD = 250;
    private static final int MIN_CARDS = 3;

    private FlashcardMaterialParts() {}

    /** The studies and page sections of one part. */
    record Part(List<FlashcardStudyMetadata> studies, List<NotionSource> notionSources) {
        int length() {
            return this.studies.stream().mapToInt(study -> study.description().length()).sum()
                    + this.notionSources.stream().mapToInt(source -> source.content().length()).sum();
        }

        /** Enough questions to cover the part without stretching a short one, never more than [maximum]. */
        int cardCount(int maximum) {
            return Math.clamp(Math.ceilDiv(this.length(), CHARACTERS_PER_CARD), Math.min(MIN_CARDS, maximum), maximum);
        }
    }

    /**
     * About how many questions the whole material holds: the sum of what each part holds, as "all the
     * content" would generate. A request never asks Gemini for more than this.
     */
    static int estimatedCards(List<FlashcardStudyMetadata> studies, List<NotionSource> notionSources) {
        return split(studies, notionSources).stream().mapToInt(part -> part.cardCount(MAX_GENERATED_FLASHCARDS)).sum();
    }

    static List<Part> split(List<FlashcardStudyMetadata> studies, List<NotionSource> notionSources) {
        List<Object> units = new ArrayList<>(studies);
        notionSources.forEach(source -> units.addAll(sections(source)));
        int total = units.stream().mapToInt(FlashcardMaterialParts::length).sum();
        int partCount = Math.clamp(Math.ceilDiv(Math.max(total, 1), PART_CHARACTERS), 1, MAX_PARTS);
        int target = Math.ceilDiv(Math.max(total, 1), partCount);
        List<List<Object>> groups = new ArrayList<>();
        List<Object> current = new ArrayList<>();
        int currentLength = 0;

        for (Object unit : units) {
            int length = length(unit);

            // Close the part once it reaches its share, keeping the last part for whatever remains.
            if (!current.isEmpty() && currentLength + length > target && groups.size() < partCount - 1) {
                groups.add(current);
                current = new ArrayList<>();
                currentLength = 0;
            }

            current.add(unit);
            currentLength += length;
        }

        if (!current.isEmpty() || groups.isEmpty()) {
            groups.add(current);
        }

        return groups.stream().map(FlashcardMaterialParts::part).toList();
    }

    /** A page cut at its headings, each section no longer than [PART_CHARACTERS], keeping its source. */
    private static List<NotionSource> sections(NotionSource source) {
        List<String> texts = new ArrayList<>();
        StringBuilder section = new StringBuilder();

        for (String line : lines(source.content())) {
            boolean heading = line.startsWith(HEADING_MARK);

            if ((heading && !section.isEmpty()) || section.length() + line.length() > PART_CHARACTERS) {
                addSection(texts, section);
                section.setLength(0);
            }

            section.append(line).append('\n');
        }

        addSection(texts, section);
        return texts.stream()
                .map(text -> new NotionSource(source.title(), text, source.pageId(), source.lastEditedTime()))
                .toList();
    }

    /**
     * The lines of a text. A line longer than [PART_CHARACTERS] is cut at the end of a sentence that fits,
     * or at the last space when no sentence ends in its second half.
     */
    private static List<String> lines(String content) {
        List<String> lines = new ArrayList<>();

        for (String line : content.split("\n")) {
            String rest = line;

            while (rest.length() > PART_CHARACTERS) {
                int sentence = rest.lastIndexOf(". ", PART_CHARACTERS - 1);
                int space = rest.lastIndexOf(' ', PART_CHARACTERS);
                int end = sentence > PART_CHARACTERS / 2 ? sentence + 1 : space > 0 ? space : PART_CHARACTERS;
                lines.add(rest.substring(0, end));
                rest = rest.substring(end).stripLeading();
            }

            lines.add(rest);
        }

        return lines;
    }

    private static void addSection(List<String> texts, StringBuilder section) {
        String text = section.toString().strip();

        if (!text.isEmpty()) {
            texts.add(text);
        }

    }

    private static int length(Object unit) {
        return unit instanceof FlashcardStudyMetadata study
                ? study.description().length()
                : ((NotionSource) unit).content().length();
    }

    private static Part part(List<Object> units) {
        List<FlashcardStudyMetadata> studies = new ArrayList<>();
        List<NotionSource> sources = new ArrayList<>();

        for (Object unit : units) {

            if (unit instanceof FlashcardStudyMetadata study) {
                studies.add(study);
            } else {
                sources.add((NotionSource) unit);
            }

        }

        return new Part(List.copyOf(studies), List.copyOf(sources));
    }
}
