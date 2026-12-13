
package com.zahbank.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EmailNotificationService {

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String senderEmail;

    public EmailNotificationService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public void sendTransactionEmail(
            String recipientEmail,
            String subject,
            String message) {

        if (recipientEmail == null || recipientEmail.trim().isEmpty()) {
            return;
        }

        if (senderEmail == null || senderEmail.trim().isEmpty()) {
            System.err.println("Email sender is not configured.");
            return;
        }

        try {
            SimpleMailMessage mail = new SimpleMailMessage();
            mail.setFrom(senderEmail);
            mail.setTo(recipientEmail);
            mail.setSubject(subject);
            mail.setText(message);

            mailSender.send(mail);

            System.out.println("Notification email sent successfully.");

        } catch (Exception e) {
            System.err.println(
                    "Notification email failed: " + e.getMessage()
            );
        }
    }
}
