
package com.zahbank.config;

import com.zahbank.service.LoginAttemptService;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class CustomAuthenticationFailureHandler
        implements AuthenticationFailureHandler {

    private final LoginAttemptService loginAttemptService;

    public CustomAuthenticationFailureHandler(
            LoginAttemptService loginAttemptService) {
        this.loginAttemptService = loginAttemptService;
    }

    @Override
    public void onAuthenticationFailure(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException exception)
            throws IOException, ServletException {

        String email = request.getParameter("email");

        if (email != null && !email.isBlank()) {
            try {
                long lockUntil =
                        loginAttemptService.recordFailedAttempt(email);

                if (lockUntil > System.currentTimeMillis()) {
                    response.sendRedirect("/login?locked=true");
                    return;
                }

            } catch (Exception e) {
                response.sendRedirect("/login?error=true");
                return;
            }
        }

        response.sendRedirect("/login?error=true");
    }
}
