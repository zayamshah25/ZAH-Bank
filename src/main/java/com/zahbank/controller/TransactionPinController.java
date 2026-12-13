
package com.zahbank.controller;

import com.zahbank.service.TransactionPinService;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class TransactionPinController {

    private final TransactionPinService transactionPinService;

    public TransactionPinController(
            TransactionPinService transactionPinService) {
        this.transactionPinService = transactionPinService;
    }

    @GetMapping("/transaction-pin")
    public String showPinPage(
            Authentication authentication,
            Model model) throws Exception {

        boolean pinConfigured = false;

        try {
            pinConfigured = transactionPinService
                    .isPinConfigured(authentication.getName());
        } catch (Exception e) {
            model.addAttribute("error", "Unable to load PIN settings.");
        }

        model.addAttribute("pinConfigured", pinConfigured);

        return "transaction-pin";
    }

    @PostMapping("/transaction-pin")
    public String setPin(
            @RequestParam String pin,
            @RequestParam String confirmPin,
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            if (!pin.equals(confirmPin)) {
                throw new IllegalArgumentException(
                        "PIN and confirmation PIN do not match!");
            }

            transactionPinService.setTransactionPin(
                    authentication.getName(), pin);

            redirectAttributes.addFlashAttribute(
                    "success", "Transaction PIN set successfully!");

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error", e.getMessage());
        }

        return "redirect:/transaction-pin";
    }
}
