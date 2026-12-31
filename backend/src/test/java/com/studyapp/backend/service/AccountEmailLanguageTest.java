package com.studyapp.backend.service;

import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AccountEmailLanguageTest {
    @AfterEach
    void clearRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @ParameterizedTest
    @CsvSource({
            "en, Confirm your email for Study App, Reset your Study App password",
            "pt-BR, Confirme seu e-mail no Study App, Redefina sua senha do Study App",
            "es-MX, Confirma tu correo en Study App, Restablece tu contraseña de Study App"
    })
    void emailsFollowTheLanguageOfTheRequest(String header, String verification, String reset) throws Exception {
        var request = new MockHttpServletRequest();
        request.addHeader("Accept-Language", header);
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));

        assertThat(this.sent(false).getSubject()).isEqualTo(verification);
        MimeMessage resetMessage = this.sent(true);
        assertThat(resetMessage.getSubject()).isEqualTo(reset);
        assertThat(resetMessage.getContent().toString()).contains("123456").doesNotContain("%s");
    }

    @Test
    void anAppThatSendsNoLanguageKeepsReceivingPortuguese() throws Exception {
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(new MockHttpServletRequest()));

        assertThat(this.sent(false).getSubject()).isEqualTo("Confirme seu e-mail no Study App");
    }

    private MimeMessage sent(boolean passwordReset) {
        JavaMailSender javaMailSender = mock(JavaMailSender.class);
        when(javaMailSender.createMimeMessage()).thenReturn(new MimeMessage((Session) null));
        var smtpAccountEmailSender = new SmtpAccountEmailSender(javaMailSender, "no-reply@study.test");

        if (passwordReset) {
            smtpAccountEmailSender.sendPasswordResetCode("person@study.test", "123456");
        } else {
            smtpAccountEmailSender.sendVerificationCode("person@study.test", "123456");
        }

        ArgumentCaptor<MimeMessage> message = ArgumentCaptor.forClass(MimeMessage.class);
        verify(javaMailSender).send(message.capture());
        return message.getValue();
    }
}
