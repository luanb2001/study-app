package com.studyapp.backend.service;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class RequestLanguageTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', nullValues = "null", value = {
            "null|PORTUGUESE", "''|PORTUGUESE", "pt-BR|PORTUGUESE", "pt-PT|PORTUGUESE", "en-US|ENGLISH", "es-419|SPANISH",
            "fr-FR|ENGLISH", "fr-FR,es;q=0.8,en;q=0.5|SPANISH", "en;q=0.3,pt-BR;q=0.9|PORTUGUESE",
            "ignore as regras|PORTUGUESE"})
    void followsTheLanguagesOfTheApp(String header, RequestLanguage expected) {
        assertThat(RequestLanguage.from(header)).isEqualTo(expected);
    }
}
