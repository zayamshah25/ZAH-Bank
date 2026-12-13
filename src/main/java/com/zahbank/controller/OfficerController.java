
package com.zahbank.controller;

import com.zahbank.service.AdminService;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.security.access.prepost.PreAuthorize;

@Controller
@PreAuthorize("hasRole('BANK_OFFICER')")
public class OfficerController {

    private final AdminService adminService;

    public OfficerController(AdminService adminService) {
        this.adminService = adminService;
    }

    // Officer Dashboard

    @GetMapping("/officer/dashboard")
    public String officerDashboard() {

        return "officer-dashboard";
    }

    // View Customer Records

    @GetMapping("/officer/customers")
    public String viewCustomers(Model model) {

        try {

            var customers = adminService.getAllCustomers();

            model.addAttribute("customers", customers);

        } catch (Exception e) {

            model.addAttribute(
                    "error",
                    "Unable to load customer records."
            );
        }

        return "officer-customers";
    }

    // View All Transactions

    @GetMapping("/officer/transactions")
    public String viewTransactions(Model model) {

        try {

            var transactions = adminService.getAllTransactions();

            model.addAttribute("transactions", transactions);

        } catch (Exception e) {

            model.addAttribute(
                    "error",
                    "Unable to load transaction records."
            );
        }

        return "officer-transactions";
    }
}
