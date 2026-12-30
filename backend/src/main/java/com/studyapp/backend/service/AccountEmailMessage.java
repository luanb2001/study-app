package com.studyapp.backend.service;

enum AccountEmailMessage {
    VERIFICATION("Confirme seu e-mail no Study App",
            "Seu código de verificação do Study App é %s. Ele vale por 15 minutos. "
                    + "Se você não criou esta conta, ignore este e-mail."),
    PASSWORD_RESET("Redefina sua senha do Study App",
            "Seu código para redefinir a senha do Study App é %s. Ele vale por 15 minutos. "
                    + "Se você não pediu essa mudança, ignore este e-mail.");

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
