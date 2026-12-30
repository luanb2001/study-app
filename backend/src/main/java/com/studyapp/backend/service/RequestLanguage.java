package com.studyapp.backend.service;

import org.springframework.http.HttpHeaders;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.List;
import java.util.Locale;

/** Languages of the app. Only the header is read, so what the client sends never reaches a prompt or a page. */
enum RequestLanguage {
    ENGLISH("en", "inglês"),
    PORTUGUESE("pt-BR", "português"),
    SPANISH("es", "espanhol");

    private final String tag;
    private final String nameInPrompt;

    RequestLanguage(String tag, String nameInPrompt) {
        this.tag = tag;
        this.nameInPrompt = nameInPrompt;
    }

    String tag() {
        return this.tag;
    }

    String nameInPrompt() {
        return this.nameInPrompt;
    }

    static RequestLanguage current() {

        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes) {
            return from(attributes.getRequest().getHeader(HttpHeaders.ACCEPT_LANGUAGE));
        }

        return PORTUGUESE;
    }

    /** Apps older than the translation send no language and are in Portuguese; other languages use English, as the app does. */
    static RequestLanguage from(String acceptLanguage) {

        if (acceptLanguage == null || acceptLanguage.isBlank()) {
            return PORTUGUESE;
        }

        try {
            List<Locale.LanguageRange> ranges = Locale.LanguageRange.parse(acceptLanguage);
            Locale match = Locale.lookup(ranges, List.of(Locale.of("pt"), Locale.of("es"), Locale.of("en")));

            return switch (match == null ? "en" : match.getLanguage()) {
                case "pt" -> PORTUGUESE;
                case "es" -> SPANISH;
                default -> ENGLISH;
            };
        } catch (IllegalArgumentException exception) {
            return PORTUGUESE;
        }
    }
}
