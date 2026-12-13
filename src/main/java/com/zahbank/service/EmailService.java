
package com.zahbank.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

@Service
public class EmailService {

    private final RestClient restClient =
            RestClient.create("https://api.resend.com");

    @Value("${app.base-url:http://localhost:8080}")
    private String baseUrl;

    @Value("${resend.api-key}")
    private String resendApiKey;

    @Value("${resend.from-email:onboarding@resend.dev}")
    private String senderEmail;

    // TEMPORARY TEST EMAIL
    private static final String TEST_EMAIL =
            "j8788270@gmail.com";

    // Common email sending method
    private void sendEmail(
            String email,
            String subject,
            String message) {

        Map<String, Object> body = Map.of(
                "from", senderEmail,
                "to", List.of(TEST_EMAIL),
                "subject", subject,
                "text", message
        );

        restClient.post()
                .uri("/emails")
                .header("Authorization", "Bearer " + resendApiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .toBodilessEntity();
    }

    // Password Reset Email
    public void sendPasswordResetEmail(
            String email,
            String token) {

        String resetLink =
                baseUrl + "/reset-password?token=" + token;

        String emailText =
                "Dear Customer,\n\n"
                        + "We received a request to reset your ZAH Bank password.\n\n"
                        + "Click the link below to reset your password:\n"
                        + resetLink + "\n\n"
                        + "This link will expire in 15 minutes "
                        + "and can only be used once.\n\n"
                        + "If you did not request this, please ignore this email.\n\n"
                        + "ZAH Bank Team";

        sendEmail(
                email,
                "ZAH Bank - Password Reset",
                emailText
        );
    }

    // Deposit and Withdrawal Transaction Email
    public void sendTransactionEmail(
            String email,
            String transactionType,
            double amount,
            String transactionId) {

        String formattedType =
                transactionType.equalsIgnoreCase("DEPOSIT")
                        ? "Deposit"
                        : "Withdrawal";

        String subject =
                "ZAH Bank - " + formattedType + " Successful";

        String emailText =
                "Dear Customer,\n\n"
                        + "Your ZAH Bank transaction has been completed successfully.\n\n"
                        + "Transaction Details:\n\n"
                        + "Transaction Type: " + formattedType + "\n"
                        + "Amount: Rs. " + String.format("%.2f", amount) + "\n"
                        + "Transaction ID: " + transactionId + "\n"
                        + "Status: SUCCESSFUL\n\n"
                        + "Thank you for banking with ZAH Bank.\n\n"
                        + "If you did not authorize this transaction, "
                        + "please contact bank support immediately.\n\n"
                        + "ZAH Bank Team";

        sendEmail(
                email,
                subject,
                emailText
        );
    }

    // Transfer Sent Email for Sender
    public void sendTransferSentEmail(
            String email,
            String senderName,
            String receiverAccountNumber,
            double amount,
            String transactionId) {

        String emailText =
                "Dear " + senderName + ",\n\n"
                        + "Your ZAH Bank fund transfer was completed successfully.\n\n"
                        + "Transfer Details:\n\n"
                        + "Transaction Type: TRANSFER SENT\n"
                        + "Receiver Account: " + receiverAccountNumber + "\n"
                        + "Amount: Rs. " + String.format("%.2f", amount) + "\n"
                        + "Transaction ID: " + transactionId + "\n"
                        + "Status: SUCCESSFUL\n\n"
                        + "Thank you for banking with ZAH Bank.\n\n"
                        + "If you did not authorize this transfer, "
                        + "please contact bank support immediately.\n\n"
                        + "ZAH Bank Team";

        sendEmail(
                email,
                "ZAH Bank - Transfer Sent Successfully",
                emailText
        );
    }

    // Transfer Received Email for Receiver
    public void sendTransferReceivedEmail(
            String email,
            String receiverName,
            String senderAccountNumber,
            double amount,
            String transactionId) {

        String emailText =
                "Dear " + receiverName + ",\n\n"
                        + "You have successfully received money in your ZAH Bank account.\n\n"
                        + "Transfer Details:\n\n"
                        + "Transaction Type: TRANSFER RECEIVED\n"
                        + "Sender Account: " + senderAccountNumber + "\n"
                        + "Amount Received: Rs. " + String.format("%.2f", amount) + "\n"
                        + "Transaction ID: " + transactionId + "\n"
                        + "Status: SUCCESSFUL\n\n"
                        + "Thank you for banking with ZAH Bank.\n\n"
                        + "ZAH Bank Team";

        sendEmail(
                email,
                "ZAH Bank - Money Received Successfully",
                emailText
        );
    }
}
