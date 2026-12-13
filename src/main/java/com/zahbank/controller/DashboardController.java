
package com.zahbank.controller;

import com.zahbank.model.Customer;
import com.zahbank.service.CustomerService;
import com.zahbank.service.NotificationService;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class DashboardController {

    private final CustomerService customerService;
    private final NotificationService notificationService;

    public DashboardController(
            CustomerService customerService,
            NotificationService notificationService) {

        this.customerService = customerService;
        this.notificationService = notificationService;
    }

    @GetMapping("/dashboard")
    public String dashboard(
            Authentication authentication,
            Model model) {

        try {
            String email = authentication.getName();

            Customer customer =
                    customerService.getCustomerByEmail(email);

            if (customer == null) {
                return "redirect:/login?error=true";
            }

            model.addAttribute("customer", customer);

            long unreadCount =
                    notificationService.getUnreadCount(
                            customer.getCustomerId()
                    );

            model.addAttribute("unreadCount", unreadCount);

            return "customer-dashboard";

        } catch (Exception e) {
            model.addAttribute(
                    "error",
                    "Unable to load account details. Please try again."
            );

            return "customer-dashboard";
        }
    }

    @GetMapping("/profile")
    public String profile(
            Authentication authentication,
            Model model) {

        try {
            String email = authentication.getName();

            Customer customer =
                    customerService.getCustomerByEmail(email);

            if (customer == null) {
                return "redirect:/login?error=true";
            }

            model.addAttribute("customer", customer);

            return "profile";

        } catch (Exception e) {
            model.addAttribute(
                    "error",
                    "Unable to load profile. Please try again."
            );

            return "profile";
        }
    }

    @PostMapping("/profile/update")
    public String updateProfile(
            Authentication authentication,
            @RequestParam String fullName,
            @RequestParam String phone,
            RedirectAttributes redirectAttributes) {

        try {
            if (fullName == null || fullName.trim().isEmpty()
                    || phone == null || phone.trim().isEmpty()) {

                redirectAttributes.addFlashAttribute(
                        "error",
                        "Name and phone number are required!"
                );

                return "redirect:/profile";
            }

            customerService.updateCustomerProfile(
                    authentication.getName(),
                    fullName,
                    phone
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Profile updated successfully!"
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Unable to update profile. Please try again."
            );
        }

        return "redirect:/profile";
    }

    @GetMapping("/change-password")
    public String showChangePasswordPage() {
        return "change-password";
    }

    @PostMapping("/change-password")
    public String changePassword(
            Authentication authentication,
            @RequestParam String currentPassword,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            RedirectAttributes redirectAttributes) {

        try {
            if (newPassword == null || newPassword.length() < 8) {
                redirectAttributes.addFlashAttribute(
                        "error",
                        "New password must contain at least 8 characters!"
                );

                return "redirect:/change-password";
            }

            if (!newPassword.equals(confirmPassword)) {
                redirectAttributes.addFlashAttribute(
                        "error",
                        "New passwords do not match!"
                );

                return "redirect:/change-password";
            }

            customerService.changePassword(
                    authentication.getName(),
                    currentPassword,
                    newPassword
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Password changed successfully!"
            );

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage()
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Unable to change password. Please try again."
            );
        }

        return "redirect:/change-password";
    }
}
