
package com.zahbank.controller;

import com.zahbank.service.BankingFacade;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Controller
@RequestMapping("/scheduled-payments")
@PreAuthorize("hasRole('CUSTOMER')")
public class ScheduledPaymentController {

    private final BankingFacade bankingFacade;

    public ScheduledPaymentController(BankingFacade bankingFacade) {
        this.bankingFacade = bankingFacade;
    }

    // Scheduled Payments Page

    @GetMapping
    public String scheduledPayments(
            Authentication authentication,
            Model model) {

        try {
            String email = authentication.getName();

            model.addAttribute(
                    "payments",
                    bankingFacade.getCustomerScheduledPayments(email)
            );

            model.addAttribute(
                    "pinConfigured",
                    bankingFacade.isPinConfigured(email)
            );

        } catch (Exception e) {
            model.addAttribute("payments", java.util.List.of());
            model.addAttribute("pinConfigured", false);
            model.addAttribute(
                    "error",
                    "Unable to load scheduled payments."
            );
        }

        return "scheduled-payments";
    }

    // Create Scheduled Payment

    @PostMapping("/create")
    public String createScheduledPayment(
            Authentication authentication,
            @RequestParam String receiverAccountNumber,
            @RequestParam double amount,
            @RequestParam(required = false) String description,
            @RequestParam String scheduledDate,
            @RequestParam String scheduledTime,
            @RequestParam String transactionPin,
            RedirectAttributes redirectAttributes) {

        try {
            String email = authentication.getName();

            boolean validPin = bankingFacade.verifyTransactionPin(
                    email,
                    transactionPin
            );

            if (!validPin) {
                throw new IllegalArgumentException(
                        "Incorrect Transaction PIN!"
                );
            }

            LocalDateTime scheduledDateTime = LocalDateTime.parse(
                    scheduledDate + "T" + scheduledTime,
                    DateTimeFormatter.ISO_LOCAL_DATE_TIME
            );

            bankingFacade.createScheduledPayment(
                    email,
                    receiverAccountNumber,
                    amount,
                    description,
                    scheduledDateTime
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Scheduled payment created successfully!"
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage() == null
                            ? "Unable to schedule payment."
                            : e.getMessage()
            );
        }

        return "redirect:/scheduled-payments";
    }

    // Cancel Scheduled Payment

    @PostMapping("/cancel")
    public String cancelScheduledPayment(
            Authentication authentication,
            @RequestParam String scheduleId,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.cancelScheduledPayment(
                    authentication.getName(),
                    scheduleId
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Scheduled payment cancelled successfully!"
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage() == null
                            ? "Unable to cancel payment."
                            : e.getMessage()
            );
        }

        return "redirect:/scheduled-payments";
    }
}
