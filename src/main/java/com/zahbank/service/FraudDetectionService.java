
package com.zahbank.service;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.Query;
import com.google.cloud.firestore.QuerySnapshot;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

@Service
public class FraudDetectionService {

    private final Firestore firestore;

    private static final ZoneId PAKISTAN_ZONE =
            ZoneId.of("Asia/Karachi");

    public FraudDetectionService(Firestore firestore) {
        this.firestore = firestore;
    }

    // Analyze transaction for suspicious activity
    public List<String> analyzeTransaction(
            String customerId,
            double amount)
            throws ExecutionException, InterruptedException {

        List<String> alerts = new ArrayList<>();

        if (customerId == null || customerId.isBlank()
                || !Double.isFinite(amount) || amount <= 0) {
            return alerts;
        }

        // Rule 1: High-value transaction
        if (amount >= 25000) {
            alerts.add(
                    "HIGH_AMOUNT: Transaction amount is unusually high."
            );
        }

        // Rule 2: Rapid transactions within five minutes
        LocalDateTime cutoff =
                LocalDateTime.now(PAKISTAN_ZONE).minusMinutes(5);

        Query query = firestore.collection("transactions")
                .whereEqualTo("customerId", customerId)
                .orderBy(
                        "transactionDate",
                        Query.Direction.DESCENDING
                )
                .limit(20);

        QuerySnapshot snapshot = query.get().get();

        int recentTransactions = 0;

        for (DocumentSnapshot document : snapshot.getDocuments()) {

            String transactionDate =
                    document.getString("transactionDate");

            if (transactionDate == null) {
                continue;
            }

            try {
                LocalDateTime transactionTime =
                        LocalDateTime.parse(transactionDate);

                if (!transactionTime.isBefore(cutoff)) {
                    recentTransactions++;
                }

            } catch (Exception ignored) {
                // Ignore invalid date records
            }
        }

        if (recentTransactions >= 4) {
            alerts.add(
                    "RAPID_TRANSACTIONS: Multiple transactions detected within five minutes."
            );
        }

        return alerts;
    }

    // Get all fraud alerts for Admin
    public List<Map<String, Object>> getAllFraudAlerts()
            throws ExecutionException, InterruptedException {

        QuerySnapshot snapshot = firestore
                .collection("fraudAlerts")
                .get()
                .get();

        List<Map<String, Object>> alerts = new ArrayList<>();

        for (DocumentSnapshot document : snapshot.getDocuments()) {

            Map<String, Object> alert = new HashMap<>();

            if (document.getData() != null) {
                alert.putAll(document.getData());
            }

            alert.put("documentId", document.getId());

            alerts.add(alert);
        }

        // Latest alerts first
        alerts.sort(
                Comparator.<Map<String, Object>, String>comparing(
                        alert -> String.valueOf(
                                alert.getOrDefault("createdAt", "")
                        )
                ).reversed()
        );

        return alerts;
    }

    // Update fraud alert status
    public void updateAlertStatus(
            String alertId,
            String status)
            throws ExecutionException, InterruptedException {

        if (alertId == null || alertId.isBlank()) {
            throw new IllegalArgumentException(
                    "Invalid alert ID!"
            );
        }

        if (!"REVIEW".equals(status)
                && !"RESOLVED".equals(status)) {

            throw new IllegalArgumentException(
                    "Invalid alert status!"
            );
        }

        var alertReference = firestore
                .collection("fraudAlerts")
                .document(alertId);

        DocumentSnapshot document =
                alertReference.get().get();

        if (!document.exists()) {
            throw new IllegalArgumentException(
                    "Fraud alert not found!"
            );
        }

        alertReference.update("status", status).get();
    }
}
