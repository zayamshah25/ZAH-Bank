
package com.zahbank.service;

import com.zahbank.model.Customer;
import com.zahbank.model.Transaction;
import com.zahbank.model.PiggyPot;
import com.zahbank.model.VirtualCard;
import com.zahbank.model.ScheduledPayment;
import com.zahbank.model.Notification;

import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Service
public class BankingFacade {

    private final TransactionService transactionService;
    private final TransactionPinService transactionPinService;
    private final PiggyPotService piggyPotService;
    private final VirtualCardService virtualCardService;
    private final ScheduledPaymentService scheduledPaymentService;
    private final NotificationService notificationService;
    private final CustomerService customerService;
    private final AdminService adminService;

    public BankingFacade(
            TransactionService transactionService,
            TransactionPinService transactionPinService,
            PiggyPotService piggyPotService,
            VirtualCardService virtualCardService,
            ScheduledPaymentService scheduledPaymentService,
            NotificationService notificationService,
            CustomerService customerService,
            AdminService adminService) {

        this.transactionService = transactionService;
        this.transactionPinService = transactionPinService;
        this.piggyPotService = piggyPotService;
        this.virtualCardService = virtualCardService;
        this.scheduledPaymentService = scheduledPaymentService;
        this.notificationService = notificationService;
        this.customerService = customerService;
        this.adminService = adminService;
    }

    // Transaction operations

    public List<Transaction> getCustomerTransactions(String email)
            throws Exception {
        return transactionService.getCustomerTransactions(email);
    }

    public void processTransaction(
            String email, String type, double amount, String description)
            throws Exception {
        transactionService.processTransaction(
                email, type, amount, description);
    }

    public Customer getCustomerByEmail(String email) throws Exception {
        return transactionService.getCustomerByEmailForTransfer(email);
    }

    public Customer getReceiver(String accountNumber) throws Exception {
        return transactionService.getReceiverByAccountNumber(accountNumber);
    }

    public boolean verifyTransactionPin(String email, String pin)
            throws Exception {
        return transactionPinService.verifyTransactionPin(email, pin);
    }

    public boolean isPinConfigured(String email) throws Exception {
        return transactionPinService.isPinConfigured(email);
    }

    public String transferFunds(
            String email, String receiverAccount, double amount)
            throws Exception {
        return transactionService.transferFunds(
                email, receiverAccount, amount);
    }

    public Map<String, Object> getTransferReceipt(
            String email, String transactionId) throws Exception {
        return transactionService.getTransferReceipt(email, transactionId);
    }

    // Piggy Pot operations

    public List<PiggyPot> getCustomerPots(String email)
            throws Exception {
        return piggyPotService.getCustomerPots(email);
    }

    public void createPot(
            String email, String potName, double targetAmount)
            throws Exception {
        piggyPotService.createPot(email, potName, targetAmount);
    }

    public void depositToPot(
            String email, String potId, double amount)
            throws Exception {
        piggyPotService.depositToPot(email, potId, amount);
    }

    public void withdrawFromPot(
            String email, String potId, double amount)
            throws Exception {
        piggyPotService.withdrawFromPot(email, potId, amount);
    }

    // Virtual Debit Card operations

    public VirtualCard getCustomerCard(String email)
            throws Exception {
        return virtualCardService.getCustomerCard(email);
    }

    public void createCard(String email)
            throws Exception {
        virtualCardService.createCard(email);
    }

    public void updateCardStatus(String email, String status)
            throws Exception {
        virtualCardService.updateCardStatus(email, status);
    }

    // Scheduled Payment operations

    public List<ScheduledPayment> getCustomerScheduledPayments(String email)
            throws Exception {
        return scheduledPaymentService.getCustomerScheduledPayments(email);
    }

    public void createScheduledPayment(
            String email,
            String receiverAccountNumber,
            double amount,
            String description,
            LocalDateTime scheduledDateTime) throws Exception {

        scheduledPaymentService.createScheduledPayment(
                email,
                receiverAccountNumber,
                amount,
                description,
                scheduledDateTime
        );
    }

    public void cancelScheduledPayment(
            String email, String scheduleId) throws Exception {
        scheduledPaymentService.cancelScheduledPayment(email, scheduleId);
    }

    // Notification operations

    public Customer getCustomerForNotifications(String email)
            throws Exception {
        return customerService.getCustomerByEmail(email);
    }

    public List<Notification> getCustomerNotifications(String customerId)
            throws Exception {
        return notificationService.getCustomerNotifications(customerId);
    }

    public long getUnreadNotificationCount(String customerId)
            throws Exception {
        return notificationService.getUnreadCount(customerId);
    }

    public void markNotificationAsRead(
            String customerId, String notificationId) throws Exception {
        notificationService.markAsRead(customerId, notificationId);
    }

    // Admin operations

    public Map<String, Object> getAdminDashboardStats()
            throws Exception {
        return adminService.getDashboardStats();
    }

    public Object getAllCustomers() throws Exception {
        return adminService.getAllCustomers();
    }

    public Object getAllTransactions() throws Exception {
        return adminService.getAllTransactions();
    }

    public Object getAllOfficers() throws Exception {
        return adminService.getAllOfficers();
    }

    public void createOfficer(
            String fullName,
            String email,
            String phone,
            String password) throws Exception {

        adminService.createOfficer(fullName, email, phone, password);
    }

    public void updateOfficerStatus(
            String officerId, String status) throws Exception {
        adminService.updateOfficerStatus(officerId, status);
    }

    public void updateCustomerStatus(
            String customerId, String status) throws Exception {
        adminService.updateCustomerStatus(customerId, status);
    }
}
