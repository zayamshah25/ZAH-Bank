
package com.zahbank.controller;

import com.zahbank.model.VirtualCard;
import com.zahbank.service.BankingFacade;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class VirtualCardController {

    private final BankingFacade bankingFacade;

    public VirtualCardController(BankingFacade bankingFacade) {
        this.bankingFacade = bankingFacade;
    }

    @GetMapping("/virtual-card")
    public String virtualCard(
            Authentication authentication,
            Model model) {

        try {
            VirtualCard card =
                    bankingFacade.getCustomerCard(
                            authentication.getName()
                    );

            model.addAttribute("card", card);

        } catch (Exception e) {
            model.addAttribute(
                    "error",
                    "Unable to load virtual card."
            );
        }

        return "virtual-card";
    }

    @PostMapping("/virtual-card/create")
    public String createCard(
            Authentication authentication,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.createCard(authentication.getName());

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Virtual debit card generated successfully!"
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage()
            );
        }

        return "redirect:/virtual-card";
    }

    @PostMapping("/virtual-card/status")
    public String updateStatus(
            Authentication authentication,
            String status,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.updateCardStatus(
                    authentication.getName(),
                    status
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Card status updated successfully!"
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    e.getMessage()
            );
        }

        return "redirect:/virtual-card";
    }
}
