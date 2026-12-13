
package com.zahbank.service;

import com.google.cloud.firestore.Firestore;
import com.zahbank.model.Customer;
import com.zahbank.model.ScheduledPayment;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

@Service
public class ScheduledPaymentService {

    private static final ZoneId PAKISTAN_ZONE =
            ZoneId.of("Asia/Karachi");

    private final Firestore firestore;
    private final CustomerService customerService;
    private final TransactionService transactionService;

    public ScheduledPaymentService(
            Firestore firestore,
            CustomerService customerService,
            TransactionService transactionService) {

        this.firestore = firestore;
        this.customerService = customerService;
        this.transactionService = transactionService;
    }

    // Create Scheduled Payment
    public String createScheduledPayment(
            String email,
            String receiverAccountNumber,
            double amount,
            String description,
            LocalDateTime scheduledDateTime)
            throws ExecutionException, InterruptedException {

        if (!Double.isFinite(amount) || amount <= 0) {
            throw new IllegalArgumentException(
                    "Invalid payment amount!"
            );
        }

        if (amount > 50000) {
            throw new IllegalArgumentException(
                    "Scheduled transfer cannot exceed Rs. 50,000!"
            );
        }

        if (scheduledDateTime == null ||
                !scheduledDateTime.isAfter(
                        LocalDateTime.now(PAKISTAN_ZONE))) {

            throw new IllegalArgumentException(
                    "Scheduled date and time must be in the future!"
            );
        }

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null ||
                !"CUSTOMER".equals(customer.getRole())) {

            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        Customer receiver =
                transactionService.getReceiverByAccountNumber(
                        receiverAccountNumber
                );

        if (customer.getCustomerId().equals(
                receiver.getCustomerId())) {

            throw new IllegalArgumentException(
                    "You cannot schedule a payment to your own account!"
            );
        }

        if (!"ACTIVE".equals(receiver.getStatus())) {
            throw new IllegalArgumentException(
                    "Receiver account is not active!"
            );
        }

        String scheduleId = UUID.randomUUID().toString();

        ScheduledPayment payment = new ScheduledPayment();

        payment.setScheduleId(scheduleId);
        payment.setCustomerId(customer.getCustomerId());
        payment.setReceiverAccountNumber(
                receiver.getAccountNumber()
        );
        payment.setReceiverName(receiver.getFullName());
        payment.setAmount(amount);
        payment.setDescription(
                description == null || description.trim().isEmpty()
                        ? "Scheduled Bank Transfer"
                        : description.trim()
        );
        payment.setScheduledDate(scheduledDateTime.toLocalDate().toString());
        payment.setScheduledTime(scheduledDateTime.toLocalTime().toString());
        payment.setStatus("PENDING");
        payment.setCreatedAt(
                LocalDateTime.now(PAKISTAN_ZONE).toString()
        );

        firestore.collection("scheduledPayments")
                .document(scheduleId)
                .set(payment)
                .get();

        return scheduleId;
    }

    // Get Customer Scheduled Payments
    public List<ScheduledPayment> getCustomerScheduledPayments(
            String email)
            throws ExecutionException, InterruptedException {

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null) {
            throw new IllegalArgumentException(
                    "Customer not found!"
            );
        }

        var result = firestore.collection("scheduledPayments")
                .whereEqualTo(
                        "customerId",
                        customer.getCustomerId()
                )
                .get()
                .get();

        List<ScheduledPayment> payments = new ArrayList<>();

        for (var document : result.getDocuments()) {

            ScheduledPayment payment =
                    document.toObject(ScheduledPayment.class);

            if (payment != null) {
                payments.add(payment);
            }
        }

        payments.sort(
                Comparator.comparing(
                        ScheduledPayment::getScheduledDate,
                        Comparator.nullsLast(Comparator.naturalOrder())
                )
        );

        return payments;
    }

    // Cancel Pending Scheduled Payment
    public void cancelScheduledPayment(
            String email,
            String scheduleId)
            throws ExecutionException, InterruptedException {

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null) {
            throw new IllegalArgumentException(
                    "Customer not found!"
            );
        }

        if (scheduleId == null || scheduleId.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Scheduled payment ID is required!"
            );
        }

        var paymentRef = firestore.collection("scheduledPayments")
                .document(scheduleId.trim());

        firestore.runTransaction(transaction -> {

            var snapshot = transaction.get(paymentRef).get();

            if (!snapshot.exists()) {
                throw new IllegalArgumentException(
                        "Scheduled payment not found!"
                );
            }

            String ownerId = snapshot.getString("customerId");
            String status = snapshot.getString("status");

            if (!customer.getCustomerId().equals(ownerId)) {
                throw new IllegalArgumentException(
                        "You cannot cancel another customer's payment!"
                );
            }

            if (!"PENDING".equals(status)) {
                throw new IllegalArgumentException(
                        "Only pending payments can be cancelled!"
                );
            }

            transaction.update(
                    paymentRef,
                    "status",
                    "CANCELLED"
            );

            return null;

        }).get();
    }

    // Automatically Check Due Payments Every 30 Seconds
    @Scheduled(fixedDelay = 30000)
    public void executeDuePayments() {

        try {

            var result = firestore.collection("scheduledPayments")
                    .whereEqualTo("status", "PENDING")
                    .get()
                    .get();

            LocalDateTime now =
                    LocalDateTime.now(PAKISTAN_ZONE);

            for (var document : result.getDocuments()) {

                ScheduledPayment payment =
                        document.toObject(ScheduledPayment.class);

                if (payment == null) {
                    continue;
                }

                LocalDateTime scheduledDateTime =
                        LocalDateTime.parse(
                                payment.getScheduledDate()
                                        + "T"
                                        + payment.getScheduledTime()
                        );

                if (!scheduledDateTime.isAfter(now)) {
                    executeSinglePayment(payment);
                }
            }

        } catch (Exception e) {
            System.err.println(
                    "Scheduled payment checking failed: "
                            + e.getMessage()
            );
        }
    }

    // Execute One Due Payment
    private void executeSinglePayment(
            ScheduledPayment payment) {

        var paymentRef = firestore.collection("scheduledPayments")
                .document(payment.getScheduleId());

        try {

            // Claim payment before execution to prevent duplicate processing.
            boolean claimed = firestore.runTransaction(transaction -> {

                var snapshot = transaction.get(paymentRef).get();

                if (!snapshot.exists() ||
                        !"PENDING".equals(
                                snapshot.getString("status"))) {
                    return false;
                }

                transaction.update(
                        paymentRef,
                        "status",
                        "PROCESSING"
                );

                return true;

            }).get();

            if (!claimed) {
                return;
            }

            Customer customer =
                    customerService.getCustomerById(
                            payment.getCustomerId()
                    );

            if (customer == null ||
                    !"ACTIVE".equals(customer.getStatus())) {

                throw new IllegalArgumentException(
                        "Sender account is not active!"
                );
            }

            // Existing transfer service applies balance,
            // daily limit and fraud detection checks.
            String transactionId =
                    transactionService.transferFunds(
                            customer.getEmail(),
                            payment.getReceiverAccountNumber(),
                            payment.getAmount()
                    );

            paymentRef.update(
                    "status", "COMPLETED",
                    "executedAt",
                    LocalDateTime.now(PAKISTAN_ZONE).toString(),
                    "transactionId", transactionId
            ).get();

        } catch (Exception e) {

            try {

                paymentRef.update(
                        "status", "FAILED",
                        "failureReason",
                        e.getMessage() == null
                                ? "Payment execution failed."
                                : e.getMessage()
                ).get();

            } catch (Exception updateException) {
                System.err.println(
                        "Could not update payment failure status: "
                                + updateException.getMessage()
                );
            }

            System.err.println(
                    "Scheduled payment execution failed: "
                            + e.getMessage()
            );
        }
    }
}
