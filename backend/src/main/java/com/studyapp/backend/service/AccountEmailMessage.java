package com.studyapp.backend.service;

enum AccountEmailMessage {
    VERIFICATION("Verify your Study App email",
            "Your Study App verification code is %s. It expires in 15 minutes. "
                    + "If you did not create this account, ignore this email."),
    PASSWORD_RESET("Reset your Study App password",
            "Your Study App password reset code is %s. It expires in 15 minutes. "
                    + "If you did not request this change, ignore this email.");

    private final String subject;
    private final String template;

    AccountEmailMessage(String subject, String template) {
        this.subject = subject;
        this.template = template;
    }

    String subject() {
        return this.subject;
    }

    String text(String code) {
        return this.template.formatted(code);
    }
}
