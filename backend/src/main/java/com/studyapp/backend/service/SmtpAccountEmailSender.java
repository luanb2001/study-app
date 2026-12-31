package com.studyapp.backend.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name = "studyapp.mail.resend-enabled", havingValue = "false", matchIfMissing = true)
public class SmtpAccountEmailSender implements AccountEmailSender {
    private static final Logger LOGGER = LoggerFactory.getLogger(SmtpAccountEmailSender.class);

    private final JavaMailSender javaMailSender;
    private final String fromAddress;

    public SmtpAccountEmailSender(
            JavaMailSender javaMailSender,
            @Value("${studyapp.mail.from}") String fromAddress) {
        this.javaMailSender = javaMailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public void sendVerificationCode(String email, String code) {
        this.send(email, AccountEmailMessage.VERIFICATION, code);
    }

    @Override
    public void sendPasswordResetCode(String email, String code) {
        this.send(email, AccountEmailMessage.PASSWORD_RESET, code);
    }

    private void send(String email, AccountEmailMessage accountEmailMessage, String code) {
        try {
            RequestLanguage requestLanguage = RequestLanguage.current();
            MimeMessage message = this.javaMailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, "UTF-8");
            helper.setFrom(this.fromAddress);
            helper.setTo(email);
            helper.setSubject(accountEmailMessage.subject(requestLanguage));
            helper.setText(accountEmailMessage.text(requestLanguage, code), false);
            this.javaMailSender.send(message);
        } catch (MessagingException | MailException exception) {
            LOGGER.warn("Could not deliver an account email.");
            throw new DeliveryException();
        }
    }
}
