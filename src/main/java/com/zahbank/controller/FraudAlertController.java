
package com.zahbank.controller;

import com.zahbank.service.FraudDetectionService;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@PreAuthorize("hasRole('ADMIN')")
public class FraudAlertController {

    private static final Logger logger =
            LoggerFactory.getLogger(FraudAlertController.class);

    private final FraudDetectionService fraudDetectionService;

    public FraudAlertController(
            FraudDetectionService fraudDetectionService) {
        this.fraudDetectionService = fraudDetectionService;
    }

    // Admin fraud monitoring page
    @GetMapping("/admin/fraud-alerts")
    public String showFraudAlerts(Model model) {

        try {
            var alerts =
                    fraudDetectionService.getAllFraudAlerts();

            model.addAttribute("alerts", alerts);

            long reviewCount = alerts.stream()
                    .filter(alert ->
                            "REVIEW".equals(alert.get("status")))
                    .count();

            long resolvedCount = alerts.stream()
                    .filter(alert ->
                            "RESOLVED".equals(alert.get("status")))
                    .count();

            model.addAttribute("totalAlerts", alerts.size());
            model.addAttribute("reviewCount", reviewCount);
            model.addAttribute("resolvedCount", resolvedCount);

        } catch (Exception e) {

            logger.error("Unable to load fraud alerts", e);

            model.addAttribute(
                    "error",
                    "Unable to load fraud monitoring data."
            );

            model.addAttribute("alerts", java.util.Collections.emptyList());
            model.addAttribute("totalAlerts", 0);
            model.addAttribute("reviewCount", 0);
            model.addAttribute("resolvedCount", 0);
        }

        return "admin-fraud-alerts";
    }

    // Update alert status
    @PostMapping("/admin/fraud-alerts/status")
    public String updateAlertStatus(
            @RequestParam String alertId,
            @RequestParam String status,
            RedirectAttributes redirectAttributes) {

        try {

            fraudDetectionService.updateAlertStatus(
                    alertId,
                    status
            );

            redirectAttributes.addFlashAttribute(
                    "success",
                    "Fraud alert status updated successfully!"
            );

        } catch (Exception e) {

            logger.error("Unable to update fraud alert status", e);

            redirectAttributes.addFlashAttribute(
                    "error",
                    "Unable to update fraud alert status."
            );
        }

        return "redirect:/admin/fraud-alerts";
    }
}
