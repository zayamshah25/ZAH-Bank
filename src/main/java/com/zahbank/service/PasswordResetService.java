
package com.zahbank.service;

import com.google.cloud.firestore.Firestore;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

@Service
public class PasswordResetService {

    private final Firestore firestore;
    private final SecureRandom secureRandom = new SecureRandom();

    public PasswordResetService(Firestore firestore) {
        this.firestore = firestore;
    }

    public String generateResetToken(String email) throws Exception {

        byte[] randomBytes = new byte[32];
        secureRandom.nextBytes(randomBytes);

        String token = Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(randomBytes);

        String tokenHash = hashToken(token);

        long expiryTime = System.currentTimeMillis()
                + TimeUnit.MINUTES.toMillis(15);

        Map<String, Object> tokenData = new HashMap<>();
        tokenData.put("email", email);
        tokenData.put("tokenHash", tokenHash);
        tokenData.put("expiryTime", expiryTime);
        tokenData.put("used", false);

        firestore.collection("passwordResetTokens")
                .document(tokenHash)
                .set(tokenData)
                .get();

        return token;
    }

    // Verify token without consuming it
    public String verifyResetToken(String token) throws Exception {

        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Invalid reset link!");
        }

        String tokenHash = hashToken(token);

        var snapshot = firestore
                .collection("passwordResetTokens")
                .document(tokenHash)
                .get()
                .get();

        if (!snapshot.exists()) {
            throw new IllegalArgumentException(
                    "Invalid or expired reset link!"
            );
        }

        String email = snapshot.getString("email");
        Long expiryTime = snapshot.getLong("expiryTime");
        Boolean used = snapshot.getBoolean("used");

        if (email == null || expiryTime == null
                || Boolean.TRUE.equals(used)
                || System.currentTimeMillis() > expiryTime) {

            throw new IllegalArgumentException(
                    "Invalid or expired reset link!"
            );
        }

        return email;
    }

    // Consume token only when password reset is submitted
    public String verifyAndConsumeToken(String token)
            throws Exception {

        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Invalid reset link!");
        }

        String tokenHash = hashToken(token);

        var documentRef = firestore
                .collection("passwordResetTokens")
                .document(tokenHash);

        return firestore.runTransaction(transaction -> {

            var snapshot = transaction.get(documentRef).get();

            if (!snapshot.exists()) {
                throw new IllegalArgumentException(
                        "Invalid or expired reset link!"
                );
            }

            String email = snapshot.getString("email");
            Long expiryTime = snapshot.getLong("expiryTime");
            Boolean used = snapshot.getBoolean("used");

            if (email == null || expiryTime == null
                    || Boolean.TRUE.equals(used)
                    || System.currentTimeMillis() > expiryTime) {

                throw new IllegalArgumentException(
                        "Invalid or expired reset link!"
                );
            }

            transaction.update(documentRef, "used", true);

            return email;

        }).get();
    }

    private String hashToken(String token) throws Exception {

        MessageDigest digest = MessageDigest.getInstance("SHA-256");

        byte[] hash = digest.digest(
                token.getBytes(StandardCharsets.UTF_8)
        );

        return Base64.getEncoder().encodeToString(hash);
    }
}
