package com.zahbank.service;

import com.zahbank.model.Customer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.concurrent.ExecutionException;

@Service
public class TransactionPinService {

    private final CustomerService customerService;
    private final PasswordEncoder passwordEncoder;

    public TransactionPinService(
            CustomerService customerService,
            PasswordEncoder passwordEncoder) {

        this.customerService = customerService;
        this.passwordEncoder = passwordEncoder;
    }

    // Set Transaction PIN
    public void setTransactionPin(String email, String pin)
            throws ExecutionException, InterruptedException {

        validatePin(pin);

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null) {
            throw new IllegalArgumentException("Customer not found!");
        }

        if (customer.getTransactionPin() != null
                && !customer.getTransactionPin().isBlank()) {
            throw new IllegalArgumentException(
                    "Transaction PIN is already set!"
            );
        }

        String hashedPin = passwordEncoder.encode(pin);

        customerService.updateTransactionPin(
                customer.getCustomerId(),
                hashedPin
        );
    }

    // Verify Transaction PIN
    public boolean verifyTransactionPin(String email, String pin)
            throws ExecutionException, InterruptedException {

        validatePin(pin);

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null
                || customer.getTransactionPin() == null
                || customer.getTransactionPin().isBlank()) {
            throw new IllegalArgumentException(
                    "Transaction PIN is not configured!"
            );
        }

        return passwordEncoder.matches(
                pin,
                customer.getTransactionPin()
        );
    }

    // Check whether Transaction PIN is configured
    public boolean isPinConfigured(String email)
            throws ExecutionException, InterruptedException {

        Customer customer =
                customerService.getCustomerByEmail(email);

        return customer != null
                && customer.getTransactionPin() != null
                && !customer.getTransactionPin().isBlank();
    }

    // Validate 4-digit PIN
    private void validatePin(String pin) {

        if (pin == null || !pin.matches("\\d{4}")) {
            throw new IllegalArgumentException(
                    "Transaction PIN must be exactly 4 digits!"
            );
        }
    }
}
