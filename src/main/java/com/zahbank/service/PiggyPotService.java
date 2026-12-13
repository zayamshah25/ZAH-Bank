
package com.zahbank.service;

import com.google.cloud.firestore.Firestore;
import com.zahbank.model.Customer;
import com.zahbank.model.PiggyPot;
import com.zahbank.model.Transaction;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

@Service
public class PiggyPotService {

    private static final ZoneId PAKISTAN_ZONE =
            ZoneId.of("Asia/Karachi");

    private final Firestore firestore;
    private final CustomerService customerService;

    public PiggyPotService(
            Firestore firestore,
            CustomerService customerService) {

        this.firestore = firestore;
        this.customerService = customerService;
    }

    // Create a new savings pot

    public void createPot(
            String email,
            String potName,
            double targetAmount)
            throws ExecutionException, InterruptedException {

        if (potName == null || potName.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Pot name is required!"
            );
        }

        if (potName.trim().length() > 40) {
            throw new IllegalArgumentException(
                    "Pot name cannot exceed 40 characters!"
            );
        }

        if (!Double.isFinite(targetAmount)
                || targetAmount <= 0) {

            throw new IllegalArgumentException(
                    "Invalid savings target!"
            );
        }

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null
                || !"CUSTOMER".equals(customer.getRole())) {

            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        String potId = UUID.randomUUID().toString();

        PiggyPot pot = new PiggyPot();

        pot.setPotId(potId);
        pot.setCustomerId(customer.getCustomerId());
        pot.setPotName(potName.trim());
        pot.setTargetAmount(targetAmount);
        pot.setSavedAmount(0.0);
        pot.setCreatedAt(
                LocalDateTime.now(PAKISTAN_ZONE).toString()
        );
        pot.setStatus("ACTIVE");

        firestore.collection("piggyPots")
                .document(potId)
                .set(pot)
                .get();
    }

    // Get only the authenticated customer's savings pots

    public List<PiggyPot> getCustomerPots(String email)
            throws ExecutionException, InterruptedException {

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null
                || !"CUSTOMER".equals(customer.getRole())) {

            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        var result = firestore.collection("piggyPots")
                .whereEqualTo(
                        "customerId",
                        customer.getCustomerId()
                )
                .get()
                .get();

        List<PiggyPot> pots = new ArrayList<>();

        for (var document : result.getDocuments()) {

            PiggyPot pot =
                    document.toObject(PiggyPot.class);

            if (pot != null) {
                pots.add(pot);
            }
        }

        pots.sort(
                Comparator.comparing(
                        PiggyPot::getCreatedAt,
                        Comparator.nullsLast(
                                Comparator.reverseOrder()
                        )
                )
        );

        return pots;
    }

    // Deposit money into a savings pot

    public void depositToPot(
            String email,
            String potId,
            double amount)
            throws ExecutionException, InterruptedException {

        validateAmount(amount);

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null
                || !"CUSTOMER".equals(customer.getRole())) {

            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        var customerRef = firestore.collection("customers")
                .document(customer.getCustomerId());

        var potRef = firestore.collection("piggyPots")
                .document(potId);

        String transactionId = UUID.randomUUID().toString();

        var transactionRef =
                firestore.collection("transactions")
                        .document(transactionId);

        firestore.runTransaction(transaction -> {

            var customerSnapshot =
                    transaction.get(customerRef).get();

            var potSnapshot =
                    transaction.get(potRef).get();

            if (!customerSnapshot.exists()
                    || !potSnapshot.exists()) {

                throw new IllegalArgumentException(
                        "Savings pot or account not found!"
                );
            }

            String ownerId =
                    potSnapshot.getString("customerId");

            String status =
                    potSnapshot.getString("status");

            if (!customer.getCustomerId().equals(ownerId)) {
                throw new IllegalArgumentException(
                        "You cannot access this savings pot!"
                );
            }

            if (!"ACTIVE".equals(status)) {
                throw new IllegalArgumentException(
                        "This savings pot is not active!"
                );
            }

            Double balance =
                    customerSnapshot.getDouble("balance");

            Double savedAmount =
                    potSnapshot.getDouble("savedAmount");

            if (balance == null || savedAmount == null) {
                throw new IllegalArgumentException(
                        "Invalid account balance!"
                );
            }

            if (balance < amount) {
                throw new IllegalArgumentException(
                        "Insufficient account balance!"
                );
            }

            double newBalance = balance - amount;
            double newSavedAmount = savedAmount + amount;

            transaction.update(
                    customerRef,
                    "balance",
                    newBalance
            );

            transaction.update(
                    potRef,
                    "savedAmount",
                    newSavedAmount
            );

            Transaction bankTransaction =
                    new Transaction(
                            transactionId,
                            customer.getCustomerId(),
                            customer.getAccountNumber(),
                            "PIGGY_POT_DEPOSIT",
                            amount,
                            "Savings pot deposit",
                            "COMPLETED",
                            LocalDateTime.now(PAKISTAN_ZONE).toString()
                    );

            transaction.set(transactionRef, bankTransaction);

            return null;

        }).get();
    }

    // Withdraw money from a savings pot

    public void withdrawFromPot(
            String email,
            String potId,
            double amount)
            throws ExecutionException, InterruptedException {

        validateAmount(amount);

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null
                || !"CUSTOMER".equals(customer.getRole())) {

            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        var customerRef = firestore.collection("customers")
                .document(customer.getCustomerId());

        var potRef = firestore.collection("piggyPots")
                .document(potId);

        String transactionId = UUID.randomUUID().toString();

        var transactionRef =
                firestore.collection("transactions")
                        .document(transactionId);

        firestore.runTransaction(transaction -> {

            var customerSnapshot =
                    transaction.get(customerRef).get();

            var potSnapshot =
                    transaction.get(potRef).get();

            if (!customerSnapshot.exists()
                    || !potSnapshot.exists()) {

                throw new IllegalArgumentException(
                        "Savings pot or account not found!"
                );
            }

            String ownerId =
                    potSnapshot.getString("customerId");

            String status =
                    potSnapshot.getString("status");

            if (!customer.getCustomerId().equals(ownerId)) {
                throw new IllegalArgumentException(
                        "You cannot access this savings pot!"
                );
            }

            if (!"ACTIVE".equals(status)) {
                throw new IllegalArgumentException(
                        "This savings pot is not active!"
                );
            }

            Double balance =
                    customerSnapshot.getDouble("balance");

            Double savedAmount =
                    potSnapshot.getDouble("savedAmount");

            if (balance == null || savedAmount == null) {
                throw new IllegalArgumentException(
                        "Invalid account balance!"
                );
            }

            if (savedAmount < amount) {
                throw new IllegalArgumentException(
                        "Insufficient savings pot balance!"
                );
            }

            transaction.update(
                    customerRef,
                    "balance",
                    balance + amount
            );

            transaction.update(
                    potRef,
                    "savedAmount",
                    savedAmount - amount
            );

            Transaction bankTransaction =
                    new Transaction(
                            transactionId,
                            customer.getCustomerId(),
                            customer.getAccountNumber(),
                            "PIGGY_POT_WITHDRAWAL",
                            amount,
                            "Savings pot withdrawal",
                            "COMPLETED",
                            LocalDateTime.now(PAKISTAN_ZONE).toString()
                    );

            transaction.set(transactionRef, bankTransaction);

            return null;

        }).get();
    }

    private void validateAmount(double amount) {

        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException(
                    "Invalid transaction amount!"
            );
        }
    }
}
