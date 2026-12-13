
package com.zahbank.service;

import com.google.cloud.firestore.Firestore;
import com.zahbank.model.Customer;
import com.zahbank.model.Notification;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutionException;

@Service
public class NotificationService {

    private final Firestore firestore;
    private final CustomerService customerService;
    private final EmailNotificationService emailNotificationService;

    public NotificationService(
            Firestore firestore,
            CustomerService customerService,
            EmailNotificationService emailNotificationService) {

        this.firestore = firestore;
        this.customerService = customerService;
        this.emailNotificationService = emailNotificationService;
    }

    public void createNotification(
            String customerId,
            String title,
            String message,
            String type
    ) throws ExecutionException, InterruptedException {

        if (customerId == null || customerId.trim().isEmpty()) {
            throw new IllegalArgumentException("Customer ID is required!");
        }

        Notification notification = new Notification();

        notification.setNotificationId(UUID.randomUUID().toString());
        notification.setCustomerId(customerId);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setType(type);
        notification.setRead(false);
        notification.setCreatedAt(
                LocalDateTime.now(ZoneId.of("Asia/Karachi")).toString()
        );

        // Save in-app notification first
        firestore.collection("notifications")
                .document(notification.getNotificationId())
                .set(notification)
                .get();

        // Send email separately; email failure won't undo notification
        try {
            Customer customer = customerService.getCustomerById(customerId);

            if (customer != null && customer.getEmail() != null) {
                emailNotificationService.sendTransactionEmail(
                        customer.getEmail(),
                        "ZAH Bank - " + title,
                        "Dear Customer,\n\n"
                                + message
                                + "\n\nNotification Type: " + type
                                + "\nDate: " + notification.getCreatedAt()
                                + "\n\nThank you,\nZAH Bank"
                );
            }

        } catch (Exception e) {
            System.err.println(
                    "Notification email error: " + e.getMessage()
            );
        }
    }

    public List<Notification> getCustomerNotifications(String customerId)
            throws ExecutionException, InterruptedException {

        List<Notification> notifications = new ArrayList<>();

        var documents = firestore.collection("notifications")
                .whereEqualTo("customerId", customerId)
                .get()
                .get();

        documents.getDocuments().forEach(document -> {
            Notification notification =
                    document.toObject(Notification.class);

            if (notification != null) {
                notification.setNotificationId(document.getId());
                notifications.add(notification);
            }
        });

        notifications.sort(
                Comparator.comparing(
                        Notification::getCreatedAt,
                        Comparator.nullsLast(Comparator.reverseOrder())
                )
        );

        return notifications;
    }

    public void markAsRead(String customerId, String notificationId)
            throws ExecutionException, InterruptedException {

        var document = firestore.collection("notifications")
                .document(notificationId)
                .get()
                .get();

        if (!document.exists()) {
            throw new IllegalArgumentException("Notification not found!");
        }

        String ownerId = document.getString("customerId");

        if (ownerId == null || !ownerId.equals(customerId)) {
            throw new IllegalArgumentException(
                    "You cannot update this notification!"
            );
        }

        document.getReference()
                .update("read", true)
                .get();
    }

    public long getUnreadCount(String customerId)
            throws ExecutionException, InterruptedException {

        var documents = firestore.collection("notifications")
                .whereEqualTo("customerId", customerId)
                .whereEqualTo("read", false)
                .get()
                .get();

        return documents.size();
    }
}
