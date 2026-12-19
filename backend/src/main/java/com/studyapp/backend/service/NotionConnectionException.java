package com.studyapp.backend.service;

public final class NotionConnectionException extends RuntimeException {
    public NotionConnectionException() {
        super("O Notion não está disponível no momento. Tente novamente em instantes.");
    }
}
