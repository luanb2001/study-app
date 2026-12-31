package com.studyapp.backend.service;

enum AccountEmailMessage {
    VERIFICATION {
        @Override
        String subject(RequestLanguage requestLanguage) {
            return switch (requestLanguage) {
                case ENGLISH -> "Confirm your email for Study App";
                case PORTUGUESE -> "Confirme seu e-mail no Study App";
                case SPANISH -> "Confirma tu correo en Study App";
            };
        }

        @Override
        String text(RequestLanguage requestLanguage, String code) {
            String template = switch (requestLanguage) {
                case ENGLISH -> "Your Study App verification code is %s. It is valid for 15 minutes. "
                        + "If you did not create this account, ignore this email.";
                case PORTUGUESE -> "Seu código de verificação do Study App é %s. Ele vale por 15 minutos. "
                        + "Se você não criou esta conta, ignore este e-mail.";
                case SPANISH -> "Tu código de verificación de Study App es %s. Vale por 15 minutos. "
                        + "Si no creaste esta cuenta, ignora este correo.";
            };
            return template.formatted(code);
        }
    },
    PASSWORD_RESET {
        @Override
        String subject(RequestLanguage requestLanguage) {
            return switch (requestLanguage) {
                case ENGLISH -> "Reset your Study App password";
                case PORTUGUESE -> "Redefina sua senha do Study App";
                case SPANISH -> "Restablece tu contraseña de Study App";
            };
        }

        @Override
        String text(RequestLanguage requestLanguage, String code) {
            String template = switch (requestLanguage) {
                case ENGLISH -> "Your code to reset your Study App password is %s. It is valid for 15 minutes. "
                        + "If you did not ask for this change, ignore this email.";
                case PORTUGUESE -> "Seu código para redefinir a senha do Study App é %s. Ele vale por 15 minutos. "
                        + "Se você não pediu essa mudança, ignore este e-mail.";
                case SPANISH -> "Tu código para restablecer la contraseña de Study App es %s. Vale por 15 minutos. "
                        + "Si no pediste este cambio, ignora este correo.";
            };
            return template.formatted(code);
        }
    };

    abstract String subject(RequestLanguage requestLanguage);

    abstract String text(RequestLanguage requestLanguage, String code);
}
