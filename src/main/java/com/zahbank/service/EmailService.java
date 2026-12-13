
package com.zahbank.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailService {

    private final JavaMailSender mailSender;

    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    @Value("${spring.mail.username}")
    private String senderEmail;

    public EmailService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendPasswordResetEmail(
            String email,
            String token) {

        String resetLink = baseUrl
                + "/reset-password?token=" + token;

        SimpleMailMessage message = new SimpleMailMessage();

        message.setFrom(senderEmail);
        message.setTo(email);
        message.setSubject("ZAH Bank - Password Reset");

        message.setText(
                "Dear Customer,\n\n"
                        + "We received a request to reset your ZAH Bank password.\n\n"
                        + "Click the link below to reset your password:\n"
                        + resetLink + "\n\n"
                        + "This link will expire in 15 minutes "
                        + "and can only be used once.\n\n"
                        + "If you did not request this, please ignore this email.\n\n"
                        + "ZAH Bank Team"
        );

        mailSender.send(message);
    }
}
