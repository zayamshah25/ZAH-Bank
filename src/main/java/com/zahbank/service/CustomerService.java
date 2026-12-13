
package com.zahbank.service;

import com.google.cloud.firestore.Firestore;
import com.zahbank.model.Customer;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

@Service
public class CustomerService {

    private final Firestore firestore;
    private final PasswordEncoder passwordEncoder;

    public CustomerService(
            Firestore firestore,
            PasswordEncoder passwordEncoder) {

        this.firestore = firestore;
        this.passwordEncoder = passwordEncoder;
    }

    // Register Customer
    public String registerCustomer(
            String fullName,
            String email,
            String phone,
            String password)
            throws ExecutionException, InterruptedException {

        String normalizedEmail = email.trim().toLowerCase();

        var existingCustomer = firestore.collection("customers")
                .whereEqualTo("email", normalizedEmail)
                .limit(1)
                .get()
                .get();

        if (!existingCustomer.isEmpty()) {
            throw new IllegalArgumentException(
                    "Email is already registered!"
            );
        }

        String customerId = UUID.randomUUID().toString();

        String accountNumber = "ZAH" +
                UUID.randomUUID().toString()
                        .replace("-", "")
                        .substring(0, 10)
                        .toUpperCase();

        Customer customer = new Customer(
                customerId,
                fullName.trim(),
                normalizedEmail,
                phone.trim(),
                passwordEncoder.encode(password),
                accountNumber,
                "CUSTOMER",
                0.0,
                LocalDateTime.now().toString()
        );

        firestore.collection("customers")
                .document(customerId)
                .set(customer)
                .get();

        return accountNumber;
    }

    // Get Customer Details Using Email
    public Customer getCustomerByEmail(String email)
            throws ExecutionException, InterruptedException {

        var result = firestore.collection("customers")
                .whereEqualTo("email", email.trim().toLowerCase())
                .limit(1)
                .get()
                .get();

        if (result.isEmpty()) {
            return null;
        }

        return result.getDocuments()
                .get(0)
                .toObject(Customer.class);
    }

    // Get Customer Details Using Customer ID
    public Customer getCustomerById(String customerId)
            throws ExecutionException, InterruptedException {

        if (customerId == null || customerId.trim().isEmpty()) {
            return null;
        }

        var document = firestore.collection("customers")
                .document(customerId.trim())
                .get()
                .get();

        if (!document.exists()) {
            return null;
        }

        return document.toObject(Customer.class);
    }

    // Update Customer Profile
    public void updateCustomerProfile(
            String email,
            String fullName,
            String phone)
            throws ExecutionException, InterruptedException {

        Customer customer = getCustomerByEmail(email);

        if (customer == null) {
            throw new IllegalArgumentException(
                    "Customer not found!"
            );
        }

        firestore.collection("customers")
                .document(customer.getCustomerId())
                .update(
                        "fullName", fullName.trim(),
                        "phone", phone.trim()
                )
                .get();
    }

    // Change Customer Password
    public void changePassword(
            String email,
            String currentPassword,
            String newPassword)
            throws ExecutionException, InterruptedException {

        Customer customer = getCustomerByEmail(email);

        if (customer == null) {
            throw new IllegalArgumentException(
                    "Customer not found!"
            );
        }

        if (!passwordEncoder.matches(
                currentPassword,
                customer.getPassword())) {

            throw new IllegalArgumentException(
                    "Current password is incorrect!"
            );
        }

        if (newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException(
                    "New password must contain at least 8 characters!"
            );
        }

        if (passwordEncoder.matches(
                newPassword,
                customer.getPassword())) {

            throw new IllegalArgumentException(
                    "New password must be different from current password!"
            );
        }

        String newPasswordHash =
                passwordEncoder.encode(newPassword);

        firestore.collection("customers")
                .document(customer.getCustomerId())
                .update("password", newPasswordHash)
                .get();
    }

    // Reset Password Using Verified Email Token
    public void resetPassword(
            String email,
            String newPassword)
            throws ExecutionException, InterruptedException {

        if (newPassword == null || newPassword.length() < 8) {
            throw new IllegalArgumentException(
                    "Password must contain at least 8 characters!"
            );
        }

        Customer customer = getCustomerByEmail(email);

        if (customer == null) {
            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        String newPasswordHash =
                passwordEncoder.encode(newPassword);

        firestore.collection("customers")
                .document(customer.getCustomerId())
                .update("password", newPasswordHash)
                .get();
    }

    // Update Customer Transaction PIN (hashed value only)
    public void updateTransactionPin(
            String customerId,
            String hashedPin)
            throws ExecutionException, InterruptedException {

        firestore.collection("customers")
                .document(customerId)
                .update("transactionPin", hashedPin)
                .get();
    }
}
