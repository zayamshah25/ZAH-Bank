
package com.zahbank.service;

import com.google.cloud.firestore.Firestore;
import com.zahbank.model.Customer;
import com.zahbank.model.Transaction;

import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;

@Service
public class TransactionService {

    private static final double DAILY_TRANSFER_LIMIT = 50000.0;

    private static final ZoneId PAKISTAN_ZONE =
            ZoneId.of("Asia/Karachi");

    private final Firestore firestore;
    private final CustomerService customerService;
    private final FraudDetectionService fraudDetectionService;
    private final NotificationService notificationService;
    private final EmailService emailService;

    private static final Logger logger =
            LoggerFactory.getLogger(TransactionService.class);

    public TransactionService(
            Firestore firestore,
            CustomerService customerService,
            FraudDetectionService fraudDetectionService,
            NotificationService notificationService,
            EmailService emailService) {

        this.firestore = firestore;
        this.customerService = customerService;
        this.fraudDetectionService = fraudDetectionService;
        this.notificationService = notificationService;
        this.emailService = emailService;
    }

    // Create notification safely
    private void notifyCustomer(
            String customerId,
            String title,
            String message,
            String type) {

        try {
            notificationService.createNotification(
                    customerId,
                    title,
                    message,
                    type
            );
        } catch (Exception e) {
            logger.error("Notification could not be created", e);
        }
    }

    // Send transaction email safely
    private void sendTransactionEmail(
            String email,
            String transactionType,
            double amount,
            String transactionId) {

        try {
            emailService.sendTransactionEmail(
                    email,
                    transactionType,
                    amount,
                    transactionId
            );

            logger.info("{} email request completed for transaction {}",
                    transactionType, transactionId);

        } catch (Exception e) {
            logger.error("Could not send {} email for transaction {}",
                    transactionType, transactionId, e);
        }
    }

    // Send transfer emails safely
    private void sendTransferEmails(
            Customer sender,
            Customer receiver,
            double amount,
            String senderTransactionId) {

        try {
            emailService.sendTransferSentEmail(
                    sender.getEmail(),
                    sender.getFullName(),
                    receiver.getAccountNumber(),
                    amount,
                    senderTransactionId
            );

            logger.info("Transfer sent email requested for sender {}",
                    sender.getCustomerId());

        } catch (Exception e) {
            logger.error("Could not send transfer email to sender", e);
        }

        try {
            emailService.sendTransferReceivedEmail(
                    receiver.getEmail(),
                    receiver.getFullName(),
                    sender.getAccountNumber(),
                    amount,
                    senderTransactionId
            );

            logger.info("Transfer received email requested for receiver {}",
                    receiver.getCustomerId());

        } catch (Exception e) {
            logger.error("Could not send transfer email to receiver", e);
        }
    }

    // Notify customer about suspicious activity
    private void notifyFraudAlerts(
            String customerId,
            List<String> alerts,
            double amount,
            String transactionType) {

        if (alerts == null || alerts.isEmpty()) {
            return;
        }

        for (String alert : alerts) {
            notifyCustomer(
                    customerId,
                    "Security Alert",
                    "Suspicious activity detected in your "
                            + transactionType
                            + " of Rs. "
                            + amount
                            + ". Details: "
                            + alert,
                    "FRAUD_ALERT"
            );
        }
    }

    // Save fraud alerts inside Firestore transaction
    private void saveFraudAlerts(
            com.google.cloud.firestore.Transaction transaction,
            String customerId,
            String transactionId,
            double amount,
            String transactionType,
            List<String> alerts) {

        if (alerts == null || alerts.isEmpty()) {
            return;
        }

        for (String alert : alerts) {

            String alertId = UUID.randomUUID().toString();

            var alertRef = firestore.collection("fraudAlerts")
                    .document(alertId);

            Map<String, Object> alertData = new HashMap<>();

            alertData.put("alertId", alertId);
            alertData.put("customerId", customerId);
            alertData.put("transactionId", transactionId);
            alertData.put("amount", amount);
            alertData.put("transactionType", transactionType);
            alertData.put("alertMessage", alert);
            alertData.put("status", "REVIEW");
            alertData.put(
                    "createdAt",
                    LocalDateTime.now(PAKISTAN_ZONE).toString()
            );

            transaction.set(alertRef, alertData);
        }
    }

    // Process Deposit and Withdrawal
    public void processTransaction(
            String email,
            String transactionType,
            double amount,
            String description)
            throws ExecutionException, InterruptedException {

        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException(
                    "Invalid transaction amount!"
            );
        }

        if (!"DEPOSIT".equals(transactionType)
                && !"WITHDRAWAL".equals(transactionType)) {

            throw new IllegalArgumentException(
                    "Invalid transaction type!"
            );
        }

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null) {
            throw new IllegalArgumentException(
                    "Customer not found!"
            );
        }

        List<String> fraudAlerts =
                fraudDetectionService.analyzeTransaction(
                        customer.getCustomerId(),
                        amount
                );

        String transactionId = UUID.randomUUID().toString();

        var customerRef = firestore.collection("customers")
                .document(customer.getCustomerId());

        var transactionRef = firestore.collection("transactions")
                .document(transactionId);

        firestore.runTransaction(transaction -> {

            var snapshot = transaction.get(customerRef).get();

            if (!snapshot.exists()) {
                throw new IllegalArgumentException(
                        "Customer account not found!"
                );
            }

            Double balanceValue = snapshot.getDouble("balance");

            if (balanceValue == null) {
                throw new IllegalArgumentException(
                        "Invalid account balance!"
                );
            }

            double currentBalance = balanceValue;
            double newBalance;

            if ("DEPOSIT".equals(transactionType)) {
                newBalance = currentBalance + amount;
            } else {

                if (currentBalance < amount) {
                    throw new IllegalArgumentException(
                            "Insufficient account balance!"
                    );
                }

                newBalance = currentBalance - amount;
            }

            transaction.update(
                    customerRef,
                    "balance",
                    newBalance
            );

            String date =
                    LocalDateTime.now(PAKISTAN_ZONE).toString();

            Transaction bankTransaction =
                    new Transaction(
                            transactionId,
                            customer.getCustomerId(),
                            customer.getAccountNumber(),
                            transactionType,
                            amount,
                            description,
                            "COMPLETED",
                            date
                    );

            transaction.set(transactionRef, bankTransaction);

            saveFraudAlerts(
                    transaction,
                    customer.getCustomerId(),
                    transactionId,
                    amount,
                    transactionType,
                    fraudAlerts
            );

            return null;

        }).get();

        String title = "DEPOSIT".equals(transactionType)
                ? "Deposit Successful"
                : "Withdrawal Successful";

        String message = "Your "
                + transactionType.toLowerCase()
                + " of Rs. "
                + amount
                + " was completed successfully. Transaction ID: "
                + transactionId;

        notifyCustomer(
                customer.getCustomerId(),
                title,
                message,
                transactionType
        );

        sendTransactionEmail(
                email,
                transactionType,
                amount,
                transactionId
        );

        notifyFraudAlerts(
                customer.getCustomerId(),
                fraudAlerts,
                amount,
                transactionType
        );
    }

    // Get customer transaction history
    public List<Transaction> getCustomerTransactions(
            String email)
            throws ExecutionException, InterruptedException {

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null) {
            throw new IllegalArgumentException(
                    "Customer not found!"
            );
        }

        var result = firestore.collection("transactions")
                .whereEqualTo(
                        "customerId",
                        customer.getCustomerId()
                )
                .get()
                .get();

        List<Transaction> transactions = new ArrayList<>();

        for (var document : result.getDocuments()) {

            Transaction transaction =
                    document.toObject(Transaction.class);

            if (transaction != null) {
                transactions.add(transaction);
            }
        }

        transactions.sort(
                Comparator.comparing(
                        Transaction::getTransactionDate,
                        Comparator.nullsLast(
                                Comparator.reverseOrder()
                        )
                )
        );

        return transactions;
    }

    // Get customer details for transfer
    public Customer getCustomerByEmailForTransfer(String email)
            throws ExecutionException, InterruptedException {

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null) {
            throw new IllegalArgumentException(
                    "Sender account not found!"
            );
        }

        return customer;
    }

    // Find receiver using account number
    public Customer getReceiverByAccountNumber(String accountNumber)
            throws ExecutionException, InterruptedException {

        if (accountNumber == null || accountNumber.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Receiver account number is required!"
            );
        }

        var result = firestore.collection("customers")
                .whereEqualTo(
                        "accountNumber",
                        accountNumber.trim()
                )
                .limit(1)
                .get()
                .get();

        if (result.isEmpty()) {
            throw new IllegalArgumentException(
                    "Receiver account not found!"
            );
        }

        Customer receiver = result.getDocuments()
                .get(0)
                .toObject(Customer.class);

        if (receiver == null) {
            throw new IllegalArgumentException(
                    "Invalid receiver account!"
            );
        }

        return receiver;
    }

    // Transfer money between two customer accounts
    // Daily transfer limit: Rs. 50,000
    public String transferFunds(
            String senderEmail,
            String receiverAccountNumber,
            double amount)
            throws ExecutionException, InterruptedException {

        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException(
                    "Invalid transfer amount!"
            );
        }

        if (amount > DAILY_TRANSFER_LIMIT) {
            throw new IllegalArgumentException(
                    "Single transfer cannot exceed Rs. 50,000!"
            );
        }

        if (receiverAccountNumber == null
                || receiverAccountNumber.trim().isEmpty()) {

            throw new IllegalArgumentException(
                    "Receiver account number is required!"
            );
        }

        Customer sender =
                customerService.getCustomerByEmail(senderEmail);

        if (sender == null) {
            throw new IllegalArgumentException(
                    "Sender account not found!"
            );
        }

        Customer receiver =
                getReceiverByAccountNumber(receiverAccountNumber);

        if (sender.getCustomerId().equals(
                receiver.getCustomerId())) {

            throw new IllegalArgumentException(
                    "You cannot transfer money to your own account!"
            );
        }

        List<String> fraudAlerts =
                fraudDetectionService.analyzeTransaction(
                        sender.getCustomerId(),
                        amount
                );

        var senderRef = firestore.collection("customers")
                .document(sender.getCustomerId());

        var receiverRef = firestore.collection("customers")
                .document(receiver.getCustomerId());

        String senderTransactionId =
                UUID.randomUUID().toString();

        String receiverTransactionId =
                UUID.randomUUID().toString();

        var senderTransactionRef =
                firestore.collection("transactions")
                        .document(senderTransactionId);

        var receiverTransactionRef =
                firestore.collection("transactions")
                        .document(receiverTransactionId);

        firestore.runTransaction(transaction -> {

            var senderSnapshot =
                    transaction.get(senderRef).get();

            var receiverSnapshot =
                    transaction.get(receiverRef).get();

            if (!senderSnapshot.exists()
                    || !receiverSnapshot.exists()) {

                throw new IllegalArgumentException(
                        "Account not found!"
                );
            }

            Double senderBalance =
                    senderSnapshot.getDouble("balance");

            Double receiverBalance =
                    receiverSnapshot.getDouble("balance");

            if (senderBalance == null
                    || receiverBalance == null) {

                throw new IllegalArgumentException(
                        "Invalid account balance!"
                );
            }

            String today =
                    LocalDate.now(PAKISTAN_ZONE).toString();

            String savedDate =
                    senderSnapshot.getString("dailyTransferDate");

            Number savedTotal =
                    (Number) senderSnapshot.get("dailyTransferTotal");

            double dailyTotal = 0.0;

            if (today.equals(savedDate) && savedTotal != null) {
                dailyTotal = savedTotal.doubleValue();
            }

            if (dailyTotal + amount > DAILY_TRANSFER_LIMIT) {

                double remaining =
                        DAILY_TRANSFER_LIMIT - dailyTotal;

                throw new IllegalArgumentException(
                        "Daily transfer limit exceeded! Remaining limit: Rs. "
                                + Math.max(0, remaining)
                );
            }

            if (senderBalance < amount) {
                throw new IllegalArgumentException(
                        "Insufficient account balance!"
                );
            }

            double newSenderBalance =
                    senderBalance - amount;

            double newReceiverBalance =
                    receiverBalance + amount;

            double updatedDailyTotal =
                    dailyTotal + amount;

            transaction.update(
                    senderRef,
                    "balance",
                    newSenderBalance
            );

            transaction.update(
                    receiverRef,
                    "balance",
                    newReceiverBalance
            );

            transaction.update(
                    senderRef,
                    "dailyTransferDate",
                    today
            );

            transaction.update(
                    senderRef,
                    "dailyTransferTotal",
                    updatedDailyTotal
            );

            String date = LocalDateTime.now(
                    PAKISTAN_ZONE
            ).toString();

            Transaction senderTransaction =
                    new Transaction(
                            senderTransactionId,
                            sender.getCustomerId(),
                            sender.getAccountNumber(),
                            "TRANSFER_SENT",
                            amount,
                            "Transfer to " + receiver.getAccountNumber(),
                            "COMPLETED",
                            date
                    );

            Transaction receiverTransaction =
                    new Transaction(
                            receiverTransactionId,
                            receiver.getCustomerId(),
                            receiver.getAccountNumber(),
                            "TRANSFER_RECEIVED",
                            amount,
                            "Transfer from " + sender.getAccountNumber(),
                            "COMPLETED",
                            date
                    );

            transaction.set(
                    senderTransactionRef,
                    senderTransaction
            );

            transaction.set(
                    receiverTransactionRef,
                    receiverTransaction
            );

            saveFraudAlerts(
                    transaction,
                    sender.getCustomerId(),
                    senderTransactionId,
                    amount,
                    "TRANSFER_SENT",
                    fraudAlerts
            );

            return null;

        }).get();

        // Notify sender
        notifyCustomer(
                sender.getCustomerId(),
                "Transfer Sent",
                "Your transfer of Rs. "
                        + amount
                        + " to account "
                        + receiver.getAccountNumber()
                        + " was completed successfully.",
                "TRANSFER_SENT"
        );

        // Notify receiver
        notifyCustomer(
                receiver.getCustomerId(),
                "Money Received",
                "You have received Rs. "
                        + amount
                        + " from account "
                        + sender.getAccountNumber()
                        + ".",
                "TRANSFER_RECEIVED"
        );

        // Send emails to both customers after successful transfer
        sendTransferEmails(
                sender,
                receiver,
                amount,
                senderTransactionId
        );

        // Notify sender about suspicious activity
        notifyFraudAlerts(
                sender.getCustomerId(),
                fraudAlerts,
                amount,
                "TRANSFER_SENT"
        );

        return senderTransactionId;
    }

    // Get transfer receipt details
    public Map<String, Object> getTransferReceipt(
            String email,
            String transactionId)
            throws ExecutionException, InterruptedException {

        if (transactionId == null || transactionId.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Transaction ID is required!"
            );
        }

        Customer sender =
                customerService.getCustomerByEmail(email);

        if (sender == null) {
            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        var transactionDocument =
                firestore.collection("transactions")
                        .document(transactionId.trim())
                        .get()
                        .get();

        if (!transactionDocument.exists()) {
            throw new IllegalArgumentException(
                    "Transaction receipt not found!"
            );
        }

        Transaction bankTransaction =
                transactionDocument.toObject(Transaction.class);

        if (bankTransaction == null
                || !sender.getCustomerId().equals(
                bankTransaction.getCustomerId())
                || !"TRANSFER_SENT".equals(
                bankTransaction.getTransactionType())) {

            throw new IllegalArgumentException(
                    "Transaction receipt not found!"
            );
        }

        String description = bankTransaction.getDescription();

        String receiverAccountNumber = null;

        if (description != null
                && description.startsWith("Transfer to ")) {

            receiverAccountNumber =
                    description.substring("Transfer to ".length()).trim();
        }

        if (receiverAccountNumber == null
                || receiverAccountNumber.isEmpty()) {

            throw new IllegalArgumentException(
                    "Receiver details unavailable!"
            );
        }

        Customer receiver =
                getReceiverByAccountNumber(receiverAccountNumber);

        Map<String, Object> receipt = new HashMap<>();

        receipt.put("transactionId", bankTransaction.getTransactionId());
        receipt.put("senderName", sender.getFullName());
        receipt.put("senderAccountNumber", sender.getAccountNumber());
        receipt.put("receiverName", receiver.getFullName());
        receipt.put("receiverAccountNumber", receiver.getAccountNumber());
        receipt.put("amount", bankTransaction.getAmount());
        receipt.put("status", bankTransaction.getStatus());
        receipt.put("transactionDate", bankTransaction.getTransactionDate());

        return receipt;
    }
}
