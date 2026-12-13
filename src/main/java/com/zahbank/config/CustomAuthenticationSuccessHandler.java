
package com.zahbank.config;

import com.zahbank.service.LoginAttemptService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthenticationSuccessHandler
        implements AuthenticationSuccessHandler {

    private final LoginAttemptService loginAttemptService;

    public CustomAuthenticationSuccessHandler(
            LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    public void onAuthenticationSuccess(
            HttpServletRequest request,
            HttpServletResponse response,
            Authentication authentication)
            throws IOException, ServletException {

        try {
            loginAttemptService.resetFailedAttempts(
                    authentication.getName()
            );
        } catch (Exception e) {
            throw new ServletException(
                    "Unable to reset login attempts.", e
            );
        }

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN"));

        boolean isBankOfficer = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_BANK_OFFICER"));

        if (isAdmin) {
            response.sendRedirect("/admin/dashboard");

        } else if (isBankOfficer) {
            response.sendRedirect("/officer/dashboard");

        } else {
            response.sendRedirect("/dashboard");
        }
    }
}
