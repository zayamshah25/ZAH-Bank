
package com.zahbank.controller;

import com.zahbank.service.BankingFacade;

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
public class PiggyPotController {

    private static final Logger logger =
            LoggerFactory.getLogger(PiggyPotController.class);

    private final BankingFacade bankingFacade;

    public PiggyPotController(BankingFacade bankingFacade) {
        this.bankingFacade = bankingFacade;
    }

    @GetMapping("/piggy-pots")
    public String piggyPots(
            Authentication authentication,
            Model model) {

        try {
            model.addAttribute(
                    "pots",
                    bankingFacade.getCustomerPots(authentication.getName())
            );

        } catch (Exception e) {
            logger.error("Unable to load Piggy Pots", e);
            model.addAttribute("pots", java.util.Collections.emptyList());
            model.addAttribute("error", "Unable to load savings pots.");
        }

        return "piggy-pots";
    }

    @PostMapping("/piggy-pots/create")
    public String createPot(
            Authentication authentication,
            @RequestParam String potName,
            @RequestParam double targetAmount,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.createPot(
                    authentication.getName(),
                    potName,
                    targetAmount
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Savings pot created successfully!"
            );

        } catch (Exception e) {
            logger.error("Piggy Pot creation failed", e);
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Unable to create savings pot: " + e.getMessage()
            );
        }

        return "redirect:/piggy-pots";
    }

    @PostMapping("/piggy-pots/deposit")
    public String deposit(
            Authentication authentication,
            @RequestParam String potId,
            @RequestParam double amount,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.depositToPot(
                    authentication.getName(),
                    potId,
                    amount
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Money added to your savings pot successfully!"
            );

        } catch (Exception e) {
            logger.error("Piggy Pot deposit failed", e);
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/piggy-pots";
    }

    @PostMapping("/piggy-pots/withdraw")
    public String withdraw(
            Authentication authentication,
            @RequestParam String potId,
            @RequestParam double amount,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.withdrawFromPot(
                    authentication.getName(),
                    potId,
                    amount
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Money withdrawn successfully!"
            );

        } catch (Exception e) {
            logger.error("Piggy Pot withdrawal failed", e);
            redirectAttributes.addFlashAttribute("error", e.getMessage());
        }

        return "redirect:/piggy-pots";
    }
}
