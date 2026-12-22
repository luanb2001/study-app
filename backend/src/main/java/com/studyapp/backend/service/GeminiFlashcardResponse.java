package com.studyapp.backend.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import com.studyapp.backend.api.ApiModels.Flashcard;
import com.studyapp.backend.api.ApiModels.SaveFlashcardRequest;
import jakarta.validation.Validator;
import com.studyapp.backend.service.FlashcardGenerationException.Reason;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static com.studyapp.backend.api.ApiModels.MAX_OPTION_LENGTH;
import static com.studyapp.backend.api.ApiModels.WRONG_OPTION_COUNT;

final class GeminiFlashcardResponse {
    private final ObjectReader jsonReader;
    private final Validator validator;

    GeminiFlashcardResponse(ObjectMapper objectMapper, Validator validator) {
        this.jsonReader = objectMapper.reader().with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS,
                DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY);
        this.validator = validator;
    }

    List<Flashcard> parse(byte[] body, String subject, int cardCount, List<String> previousQuestions) {
        try {
            JsonNode envelope = this.jsonReader.readTree(body);
            JsonNode candidates = envelope.path("candidates");

            if (!candidates.isArray() || candidates.size() != 1 || envelope.path("promptFeedback").has("blockReason")) {
                throw this.invalid();
            }

            JsonNode candidate = candidates.get(0);

            if (!"STOP".equals(candidate.path("finishReason").textValue())) {
                throw this.invalid();
            }

            return this.cards(this.answerText(candidate.path("content").path("parts")), subject, cardCount,
                    previousQuestions);
        } catch (IOException exception) {
            throw this.invalid();
        }
    }

    private String answerText(JsonNode parts) {

        if (!parts.isArray()) {
            throw this.invalid();
        }

        StringBuilder text = new StringBuilder();

        for (JsonNode part : parts) {

            if (part.path("thought").asBoolean(false)) {
                continue;
            }

            if (!part.path("text").isTextual()) {
                throw this.invalid();
            }

            text.append(part.get("text").textValue());
        }

        return text.toString();
    }

    private List<Flashcard> cards(String text, String subject, int cardCount, List<String> previousQuestions)
            throws JsonProcessingException {
        JsonNode array = this.jsonReader.readTree(text);

        if (!array.isArray() || array.isEmpty() || array.size() > cardCount) {
            throw this.invalid();
        }

        List<Flashcard> cards = new ArrayList<>();
        Set<String> questions = new HashSet<>();

        for (String previous : previousQuestions) {
            questions.add(this.questionKey(previous));
        }

        for (JsonNode item : array) {
            String question = item.path("question").textValue();
            String answer = item.path("answer").textValue();
            List<String> wrongOptions = this.wrongOptions(item.path("wrongOptions"));

            if (!item.isObject() || item.size() != 3 || answer == null || answer.length() > MAX_OPTION_LENGTH
                    || !this.validator.validate(new SaveFlashcardRequest(subject, question, answer, wrongOptions))
                            .isEmpty()) {
                throw this.invalid();
            }

            // One repeated question does not justify discarding the batch and spending more quota.
            if (questions.add(this.questionKey(question))) {
                cards.add(new Flashcard(question.strip(), answer.strip(),
                        wrongOptions.stream().map(String::strip).toList()));
            }

        }

        if (cards.isEmpty()) {
            throw this.invalid();
        }

        return List.copyOf(cards);
    }

    /** Exactly three texts; anything else makes the card invalid. */
    private List<String> wrongOptions(JsonNode options) {

        if (!options.isArray() || options.size() != WRONG_OPTION_COUNT) {
            throw this.invalid();
        }

        List<String> texts = new ArrayList<>();

        for (JsonNode option : options) {

            if (!option.isTextual()) {
                throw this.invalid();
            }

            texts.add(option.textValue());
        }

        return texts;
    }

    private String questionKey(String question) {
        return question.strip().toLowerCase(Locale.ROOT);
    }

    private FlashcardGenerationException invalid() {
        return new FlashcardGenerationException(Reason.PROVIDER_FAILURE, "Gemini retornou uma resposta inválida ou incompleta.");
    }
}
