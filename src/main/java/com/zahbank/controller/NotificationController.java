
package com.zahbank.controller;

import com.zahbank.model.Customer;
import com.zahbank.service.BankingFacade;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/notifications")
@PreAuthorize("hasRole('CUSTOMER')")
public class NotificationController {

    private final BankingFacade bankingFacade;

    public NotificationController(BankingFacade bankingFacade) {
        this.bankingFacade = bankingFacade;
    }

    @GetMapping
    public String notifications(
            Authentication authentication,
            Model model) {

        try {
            String email = authentication.getName();

            Customer customer =
                    bankingFacade.getCustomerForNotifications(email);

            if (customer == null) {
                model.addAttribute("error", "Customer account not found!");
                model.addAttribute(
                        "notifications",
                        java.util.Collections.emptyList()
                );
                model.addAttribute("unreadCount", 0);
                return "notifications";
            }

            model.addAttribute(
                    "notifications",
                    bankingFacade.getCustomerNotifications(
                            customer.getCustomerId()
                    )
            );

            model.addAttribute(
                    "unreadCount",
                    bankingFacade.getUnreadNotificationCount(
                            customer.getCustomerId()
                    )
            );

        } catch (Exception e) {
            model.addAttribute(
                    "error",
                    "Unable to load notifications!"
            );
            model.addAttribute(
                    "notifications",
                    java.util.Collections.emptyList()
            );
            model.addAttribute("unreadCount", 0);
        }

        return "notifications";
    }

    @PostMapping("/read")
    public String markAsRead(
            @RequestParam String notificationId,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            Customer customer =
                    bankingFacade.getCustomerForNotifications(
                            authentication.getName()
                    );

            if (customer == null) {
                throw new IllegalArgumentException(
                        "Customer not found!"
                );
            }

            bankingFacade.markNotificationAsRead(
                    customer.getCustomerId(),
                    notificationId
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Notification marked as read!"
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage() == null
                            ? "Unable to update notification."
                            : e.getMessage()
            );
        }

        return "redirect:/notifications";
    }
}
