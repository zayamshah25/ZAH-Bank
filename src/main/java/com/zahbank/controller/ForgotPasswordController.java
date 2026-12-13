
package com.zahbank.controller;

import com.google.cloud.firestore.Firestore;
import com.zahbank.service.EmailService;
import com.zahbank.service.PasswordResetService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ForgotPasswordController {

    private static final Logger logger =
            LoggerFactory.getLogger(ForgotPasswordController.class);

    private final Firestore firestore;
    private final PasswordResetService passwordResetService;
    private final EmailService emailService;

    public ForgotPasswordController(
            Firestore firestore,
            PasswordResetService passwordResetService,
            EmailService emailService) {

        this.firestore = firestore;
        this.passwordResetService = passwordResetService;
        this.emailService = emailService;
    }

    @GetMapping("/forgot-password")
    public String showForgotPasswordPage() {
        return "forgot-password";
    }

    @PostMapping("/forgot-password")
    public String processForgotPassword(
            @RequestParam String email,
            RedirectAttributes redirectAttributes) {

        String message =
                "If an account exists with this email, "
                        + "a password reset link will be sent.";

        try {
            String normalizedEmail =
                    email.trim().toLowerCase();

            var result = firestore.collection("customers")
                    .whereEqualTo("email", normalizedEmail)
                    .limit(1)
                    .get()
                    .get();

            if (result.isEmpty()) {
                logger.warn("Password reset requested for an email not found in customers collection.");
            } else {
                String token =
                        passwordResetService.generateResetToken(
                                normalizedEmail
                        );

                emailService.sendPasswordResetEmail(
                        normalizedEmail,
                        token
                );

                logger.info("Password reset email sending completed.");
            }

        } catch (Exception e) {
            logger.error("Password reset email process failed.", e);
        }

        redirectAttributes.addFlashAttribute(
                "message", message
        );

        return "redirect:/forgot-password";
    }
}
