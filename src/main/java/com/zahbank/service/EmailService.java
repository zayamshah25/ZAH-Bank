
package com.zahbank.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class EmailService {

    private final RestClient restClient;

    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    @Value("${resend.api-key}")
    private String resendApiKey;

    @Value("${resend.from-email:onboarding@resend.dev}")
    private String senderEmail;

    public EmailService(RestClient.Builder builder) {
        this.restClient = builder
                .baseUrl("https://api.resend.com")
                .build();
    }

    public void sendPasswordResetEmail(
            String email,
            String token) {

        String resetLink = baseUrl
                + "/reset-password?token=" + token;

        String emailText =
                "Dear Customer,\n\n"
                        + "We received a request to reset your ZAH Bank password.\n\n"
                        + "Click the link below to reset your password:\n"
                        + resetLink + "\n\n"
                        + "This link will expire in 15 minutes "
                        + "and can only be used once.\n\n"
                        + "If you did not request this, please ignore this email.\n\n"
                        + "ZAH Bank Team";

        Map<String, Object> body = Map.of(
                "from", senderEmail,
                "to", List.of(email),
                "subject", "ZAH Bank - Password Reset",
                "text", emailText
        );

        restClient.post()
                .uri("/emails")
                .header("Authorization", "Bearer " + resendApiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }
}
