
package com.zahbank.controller;

import com.zahbank.service.BankingFacade;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final BankingFacade bankingFacade;

    public AdminController(BankingFacade bankingFacade) {
        this.bankingFacade = bankingFacade;
    }

    // Admin Dashboard

    @GetMapping("/admin/dashboard")
    public String adminDashboard(Model model) {

        try {
            var stats = bankingFacade.getAdminDashboardStats();

            model.addAttribute("totalCustomers",
                    stats.get("totalCustomers"));

            model.addAttribute("totalTransactions",
                    stats.get("totalTransactions"));

            model.addAttribute("totalBalance",
                    stats.get("totalBalance"));

        } catch (Exception e) {
            model.addAttribute("error",
                    "Unable to load admin dashboard statistics.");
        }

        return "admin-dashboard";
    }

    // Manage All Customers

    @GetMapping("/admin/customers")
    public String manageCustomers(Model model) {

        try {
            model.addAttribute(
                    "customers",
                    bankingFacade.getAllCustomers()
            );

        } catch (Exception e) {
            model.addAttribute("error",
                    "Unable to load customer records.");
        }

        return "admin-customers";
    }

    // View All Bank Transactions

    @GetMapping("/admin/transactions")
    public String manageTransactions(Model model) {

        try {
            model.addAttribute(
                    "transactions",
                    bankingFacade.getAllTransactions()
            );

        } catch (Exception e) {
            model.addAttribute("error",
                    "Unable to load bank transactions.");
        }

        return "admin-transactions";
    }

    // Officer Management Page

    @GetMapping("/admin/officers")
    public String manageOfficers(Model model) {

        try {
            model.addAttribute(
                    "officers",
                    bankingFacade.getAllOfficers()
            );

        } catch (Exception e) {
            model.addAttribute("error",
                    "Unable to load officer records.");
        }

        return "admin-officers";
    }

    // Create New Bank Officer

    @PostMapping("/admin/officer/create")
    public String createOfficer(
            @RequestParam String fullName,
            @RequestParam String email,
            @RequestParam(required = false) String phone,
            @RequestParam String password,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.createOfficer(
                    fullName, email, phone, password
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Bank Officer account created successfully!"
            );

        } catch (IllegalArgumentException e) {
            redirectAttributes.addFlashAttribute("error", e.getMessage());

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Unable to create Bank Officer account."
            );
        }

        return "redirect:/admin/officers";
    }

    // Activate or Deactivate Officer Account

    @PostMapping("/admin/officer/status")
    public String updateOfficerStatus(
            @RequestParam String officerId,
            @RequestParam String status,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.updateOfficerStatus(officerId, status);

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Officer account status updated successfully!"
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Unable to update officer account status."
            );
        }

        return "redirect:/admin/officers";
    }

    // Activate or Deactivate Customer Account

    @PostMapping("/admin/customer/status")
    public String updateCustomerStatus(
            @RequestParam String customerId,
            @RequestParam String status,
            RedirectAttributes redirectAttributes) {

        try {
            bankingFacade.updateCustomerStatus(customerId, status);

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Customer account status updated successfully!"
            );

        } catch (Exception e) {
            redirectAttributes.addFlashAttribute(
                    "error",
                    "Unable to update customer account status."
            );
        }

        return "redirect:/admin/customers";
    }
}
