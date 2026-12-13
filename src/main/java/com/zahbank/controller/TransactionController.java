
package com.zahbank.controller;

import com.zahbank.model.Customer;
import com.zahbank.service.BankingFacade;

import jakarta.servlet.http.HttpSession;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class TransactionController {

    private static final Logger logger =
            LoggerFactory.getLogger(TransactionController.class);

    private final BankingFacade bankingFacade;

    public TransactionController(BankingFacade bankingFacade) {
        this.bankingFacade = bankingFacade;
    }

    @GetMapping("/transactions")
    public String showTransactions(
            Authentication authentication,
            Model model) {

        try {
            var transactions =
                    bankingFacade.getCustomerTransactions(
                            authentication.getName()
                    );

            model.addAttribute("transactions", transactions);

        } catch (Exception e) {
            logger.error("Unable to load transactions", e);
            model.addAttribute("error", "Unable to load transactions.");
        }

        return "transactions";
    }

    @PostMapping("/transaction/process")
    public String processTransaction(
            Authentication authentication,
            @RequestParam String transactionType,
            @RequestParam double amount,
            @RequestParam(required = false) String description,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.processTransaction(
                    authentication.getName(),
                    transactionType,
                    amount,
                    description == null ? "" : description
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    transactionType + " successful!"
            );

        } catch (IllegalArgumentException e) {
            logger.warn("Transaction validation failed: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("error", e.getMessage());

        } catch (Exception e) {
            logger.error("Transaction processing failed", e);
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Transaction failed. Please try again."
            );
        }

        return "redirect:/transactions";
    }

    @PostMapping("/transaction/transfer")
    public String confirmReceiver(
            Authentication authentication,
            @RequestParam String receiverAccountNumber,
            @RequestParam double amount,
            HttpSession session,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {
            if (!Double.isFinite(amount) || amount <= 0) {
                throw new IllegalArgumentException("Invalid transfer amount!");
            }

            if (amount > 50000) {
                throw new IllegalArgumentException(
                        "Single transfer cannot exceed Rs. 50,000!"
                );
            }

            Customer sender = bankingFacade.getCustomerByEmail(
                    authentication.getName()
            );

            Customer receiver = bankingFacade.getReceiver(
                    receiverAccountNumber
            );

            if (sender == null || receiver == null) {
                throw new IllegalArgumentException(
                        "Customer account not found!"
                );
            }

            if (sender.getCustomerId().equals(receiver.getCustomerId())) {
                throw new IllegalArgumentException(
                        "You cannot transfer money to your own account!"
                );
            }

            session.setAttribute(
                    "pendingReceiverAccount",
                    receiver.getAccountNumber()
            );

            session.setAttribute("pendingTransferAmount", amount);

            String receiverName = receiver.getFullName();

            if (receiverName == null || receiverName.isBlank()) {
                receiverName = "ZAH Bank Customer";
            }

            model.addAttribute("receiverName", receiverName);
            model.addAttribute(
                    "receiverAccountNumber",
                    receiver.getAccountNumber()
            );
            model.addAttribute("amount", amount);

            return "transfer-confirmation";

        } catch (IllegalArgumentException e) {
            clearPendingTransfer(session);
            logger.warn("Receiver verification failed: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("error", e.getMessage());

        } catch (Exception e) {
            clearPendingTransfer(session);
            logger.error("Unable to verify transfer receiver", e);
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Unable to verify receiver. Please try again."
            );
        }

        return "redirect:/transactions";
    }

    @PostMapping("/transaction/confirm-transfer")
    public String completeTransfer(
            Authentication authentication,
            @RequestParam String transactionPin,
            HttpSession session,
            RedirectAttributes redirectAttributes) {

        try {
            String receiverAccountNumber =
                    (String) session.getAttribute("pendingReceiverAccount");

            Double amount =
                    (Double) session.getAttribute("pendingTransferAmount");

            if (receiverAccountNumber == null || amount == null) {
                throw new IllegalArgumentException(
                        "Transfer session expired. Please try again."
                );
            }

            if (!Double.isFinite(amount) || amount <= 0 || amount > 50000) {
                throw new IllegalArgumentException("Invalid transfer amount!");
            }

            boolean pinValid = bankingFacade.verifyTransactionPin(
                    authentication.getName(),
                    transactionPin
            );

            if (!pinValid) {
                throw new IllegalArgumentException(
                        "Incorrect Transaction PIN!"
                );
            }

            String transactionId = bankingFacade.transferFunds(
                    authentication.getName(),
                    receiverAccountNumber,
                    amount
            );

            clearPendingTransfer(session);

            return "redirect:/transaction/receipt?id=" + transactionId;

        } catch (IllegalArgumentException e) {
            clearPendingTransfer(session);
            logger.warn("Transfer validation failed: {}", e.getMessage());
            redirectAttributes.addFlashAttribute("error", e.getMessage());

        } catch (Exception e) {
            clearPendingTransfer(session);
            logger.error("Transfer processing failed", e);
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Transfer failed. Please try again."
            );
        }

        return "redirect:/transactions";
    }

    @GetMapping("/transaction/receipt")
    public String showTransferReceipt(
            Authentication authentication,
            @RequestParam("id") String transactionId,
            Model model) {

        try {
            var receipt = bankingFacade.getTransferReceipt(
                    authentication.getName(),
                    transactionId
            );

            model.addAttribute("receipt", receipt);

            return "transfer-receipt";

        } catch (Exception e) {
            logger.error("Unable to load transaction receipt", e);
            model.addAttribute(
                    "error",
                    "Unable to find this transaction receipt."
            );

            return "receipt-error";
        }
    }

    private void clearPendingTransfer(HttpSession session) {
        session.removeAttribute("pendingReceiverAccount");
        session.removeAttribute("pendingTransferAmount");
    }
}
