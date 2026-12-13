
package com.zahbank.service;

import com.google.cloud.firestore.Firestore;
import com.zahbank.model.Customer;
import com.zahbank.model.VirtualCard;

import org.springframework.stereotype.Service;

import java.security.SecureRandom;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

@Service
public class VirtualCardService {

    private static final ZoneId PAKISTAN_ZONE =
            ZoneId.of("Asia/Karachi");

    private static final SecureRandom RANDOM =
            new SecureRandom();

    private final Firestore firestore;
    private final CustomerService customerService;

    public VirtualCardService(
            Firestore firestore,
            CustomerService customerService) {

        this.firestore = firestore;
        this.customerService = customerService;
    }

    // Generate a demo virtual debit card

    public VirtualCard createCard(String email)
            throws ExecutionException, InterruptedException {

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null ||
                !"CUSTOMER".equals(customer.getRole())) {

            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        VirtualCard existingCard = getCustomerCard(email);

        if (existingCard != null) {
            throw new IllegalArgumentException(
                    "You already have a virtual debit card!"
            );
        }

        String cardId = UUID.randomUUID().toString();

        VirtualCard card = new VirtualCard();

        card.setCardId(cardId);
        card.setCustomerId(customer.getCustomerId());
        card.setCardholderName(customer.getFullName());
        card.setCardNumber(generateCardNumber());

        card.setExpiryDate(
                LocalDate.now(PAKISTAN_ZONE)
                        .plusYears(3)
                        .format(DateTimeFormatter.ofPattern("MM/yy"))
        );

        // Demo-only CVV. Never store real card CVV in plaintext.
        card.setCvv(generateCvv());

        card.setStatus("ACTIVE");

        card.setCreatedAt(
                LocalDate.now(PAKISTAN_ZONE).toString()
        );

        firestore.collection("virtualCards")
                .document(cardId)
                .set(card)
                .get();

        return card;
    }

    // Get authenticated customer's card

    public VirtualCard getCustomerCard(String email)
            throws ExecutionException, InterruptedException {

        Customer customer =
                customerService.getCustomerByEmail(email);

        if (customer == null ||
                !"CUSTOMER".equals(customer.getRole())) {

            throw new IllegalArgumentException(
                    "Customer account not found!"
            );
        }

        var result = firestore.collection("virtualCards")
                .whereEqualTo(
                        "customerId",
                        customer.getCustomerId()
                )
                .limit(1)
                .get()
                .get();

        if (result.isEmpty()) {
            return null;
        }

        return result.getDocuments()
                .get(0)
                .toObject(VirtualCard.class);
    }

    // Freeze or unfreeze customer's card

    public void updateCardStatus(
            String email,
            String status)
            throws ExecutionException, InterruptedException {

        if (!"ACTIVE".equals(status) &&
                !"FROZEN".equals(status)) {

            throw new IllegalArgumentException(
                    "Invalid card status!"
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

        var result = firestore.collection("virtualCards")
                .whereEqualTo(
                        "customerId",
                        customer.getCustomerId()
                )
                .limit(1)
                .get()
                .get();

        if (result.isEmpty()) {
            throw new IllegalArgumentException(
                    "Virtual card not found!"
            );
        }

        var cardDocument = result.getDocuments().get(0);

        cardDocument.getReference()
                .update("status", status)
                .get();
    }

    private String generateCardNumber() {

        StringBuilder number = new StringBuilder("4");

        for (int i = 0; i < 15; i++) {
            number.append(RANDOM.nextInt(10));
        }

        return number.toString();
    }

    private String generateCvv() {

        return String.format(
                "%03d",
                RANDOM.nextInt(1000)
        );
    }
}
