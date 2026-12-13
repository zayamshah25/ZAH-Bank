
package com.zahbank.controller;

import com.zahbank.service.CustomerService;
import com.zahbank.service.PasswordResetService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ResetPasswordController {

    private final PasswordResetService passwordResetService;
    private final CustomerService customerService;

    public ResetPasswordController(
            PasswordResetService passwordResetService,
            CustomerService customerService) {

        this.passwordResetService = passwordResetService;
        this.customerService = customerService;
    }

    // Show Reset Password Page

    @GetMapping("/reset-password")
    public String showResetPasswordPage(
            @RequestParam String token,
            Model model) {

        try {

            // Verify without consuming token
            passwordResetService.verifyResetToken(token);

            model.addAttribute("token", token);
            model.addAttribute("validToken", true);

        } catch (Exception e) {

            model.addAttribute(
                    "error",
                    "This password reset link is invalid or expired."
            );

            model.addAttribute("validToken", false);
        }

        return "reset-password";
    }

    // Submit New Password

    @PostMapping("/reset-password")
    public String resetPassword(
            @RequestParam String token,
            @RequestParam String newPassword,
            @RequestParam String confirmPassword,
            Model model,
            RedirectAttributes redirectAttributes) {

        try {

            if (newPassword == null || newPassword.length() < 8) {
                throw new IllegalArgumentException(
                        "Password must contain at least 8 characters!"
                );
            }

            if (!newPassword.equals(confirmPassword)) {
                throw new IllegalArgumentException(
                        "Passwords do not match!"
                );
            }

            // Consume token and get verified email
            String email =
                    passwordResetService.verifyAndConsumeToken(token);

            customerService.resetPassword(email, newPassword);

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Password reset successful! Please login."
            );

            return "redirect:/login";

        } catch (Exception e) {

            model.addAttribute(
                    "error",
                    "Password reset failed. Please request a new reset link."
            );

            model.addAttribute("validToken", false);

            return "reset-password";
        }
    }
}
