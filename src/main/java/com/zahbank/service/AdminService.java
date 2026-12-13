
package com.zahbank.service;

import com.google.cloud.firestore.Firestore;
import com.zahbank.model.Customer;
import com.zahbank.model.Transaction;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;
import java.util.List;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.UUID;

@Service
public class AdminService {

    private final Firestore firestore;
    private final PasswordEncoder passwordEncoder;

    public AdminService(
            Firestore firestore,
            PasswordEncoder passwordEncoder) {

        this.firestore = firestore;
        this.passwordEncoder = passwordEncoder;
    }

    // Get Admin Dashboard Statistics

    public Map<String, Object> getDashboardStats()
            throws Exception {

        var customers = firestore.collection("customers")
                .whereEqualTo("role", "CUSTOMER")
                .get()
                .get();

        var transactions = firestore.collection("transactions")
                .get()
                .get();

        long totalCustomers = customers.size();
        long totalTransactions = transactions.size();

        double totalBalance = 0.0;

        for (var document : customers.getDocuments()) {

            Double balance = document.getDouble("balance");

            if (balance != null) {
                totalBalance += balance;
            }
        }

        Map<String, Object> stats = new HashMap<>();

        stats.put("totalCustomers", totalCustomers);
        stats.put("totalTransactions", totalTransactions);
        stats.put("totalBalance", totalBalance);

        return stats;
    }

    // Get All Registered Customers

    public List<Customer> getAllCustomers()
            throws Exception {

        var result = firestore.collection("customers")
                .whereEqualTo("role", "CUSTOMER")
                .get()
                .get();

        List<Customer> customers = new ArrayList<>();

        for (var document : result.getDocuments()) {

            Customer customer =
                    document.toObject(Customer.class);

            if (customer != null) {

                customer.setPassword(null);

                if (customer.getStatus() == null) {
                    customer.setStatus("ACTIVE");
                }

                customers.add(customer);
            }
        }

        return customers;
    }

    // Create Bank Officer Account

    public void createOfficer(
            String fullName,
            String email,
            String phone,
            String password)
            throws Exception {

        if (fullName == null || fullName.trim().isEmpty()
                || email == null || email.trim().isEmpty()
                || password == null || password.length() < 8) {

            throw new IllegalArgumentException(
                    "Please provide valid officer details!"
            );
        }

        String normalizedEmail = email.trim().toLowerCase();

        var existing = firestore.collection("customers")
                .whereEqualTo("email", normalizedEmail)
                .get()
                .get();

        if (!existing.isEmpty()) {
            throw new IllegalArgumentException(
                    "An account with this email already exists!"
            );
        }

        String officerId = UUID.randomUUID().toString();

        String hashedPassword =
                passwordEncoder.encode(password);

        Customer officer = new Customer(
                officerId,
                fullName.trim(),
                normalizedEmail,
                phone == null ? "" : phone.trim(),
                hashedPassword,
                null,
                "BANK_OFFICER",
                0.0,
                LocalDateTime.now().toString()
        );

        officer.setStatus("ACTIVE");

        firestore.collection("customers")
                .document(officerId)
                .set(officer)
                .get();
    }

    // Get All Bank Officers

    public List<Customer> getAllOfficers()
            throws Exception {

        var result = firestore.collection("customers")
                .whereEqualTo("role", "BANK_OFFICER")
                .get()
                .get();

        List<Customer> officers = new ArrayList<>();

        for (var document : result.getDocuments()) {

            Customer officer =
                    document.toObject(Customer.class);

            if (officer != null) {

                officer.setPassword(null);
                officer.setTransactionPin(null);

                if (officer.getStatus() == null) {
                    officer.setStatus("ACTIVE");
                }

                officers.add(officer);
            }
        }

        return officers;
    }

    // Activate or Deactivate Customer Account

    public void updateCustomerStatus(
            String customerId,
            String status)
            throws Exception {

        if (customerId == null || customerId.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Customer ID is required!"
            );
        }

        if (!"ACTIVE".equals(status)
                && !"INACTIVE".equals(status)) {

            throw new IllegalArgumentException(
                    "Invalid account status!"
            );
        }

        var customerRef = firestore.collection("customers")
                .document(customerId);

        var snapshot = customerRef.get().get();

        if (!snapshot.exists()
                || !"CUSTOMER".equals(snapshot.getString("role"))) {

            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        customerRef.update("status", status).get();
    }

    // Activate or Deactivate Officer Account

    public void updateOfficerStatus(
            String officerId,
            String status)
            throws Exception {

        if (officerId == null || officerId.trim().isEmpty()) {
            throw new IllegalArgumentException(
                    "Officer ID is required!"
            );
        }

        if (!"ACTIVE".equals(status)
                && !"INACTIVE".equals(status)) {

            throw new IllegalArgumentException(
                    "Invalid officer status!"
            );
        }

        var officerRef = firestore.collection("customers")
                .document(officerId);

        var snapshot = officerRef.get().get();

        if (!snapshot.exists()
                || !"BANK_OFFICER".equals(snapshot.getString("role"))) {

            throw new IllegalArgumentException(
                    "Officer account not found!"
            );
        }

        officerRef.update("status", status).get();
    }

    // Get All Bank Transactions

    public List<Transaction> getAllTransactions()
            throws Exception {

        var result = firestore.collection("transactions")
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
}
