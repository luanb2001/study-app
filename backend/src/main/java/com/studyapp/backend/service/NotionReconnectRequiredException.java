package com.studyapp.backend.service;

public final class NotionReconnectRequiredException extends RuntimeException {
    public NotionReconnectRequiredException() {
        super("O Notion encerrou o acesso desta conexão. Conecte a conta novamente.");
    }
}
