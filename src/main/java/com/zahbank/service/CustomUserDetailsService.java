
package com.zahbank.service;

import com.google.cloud.firestore.Firestore;

import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.authentication.LockedException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final Firestore firestore;

    public CustomUserDetailsService(Firestore firestore) {
        this.firestore = firestore;
    }

    @Override
    public UserDetails loadUserByUsername(String email)
            throws UsernameNotFoundException {

        try {

            var result = firestore.collection("customers")
                    .whereEqualTo("email", email.trim().toLowerCase())
                    .limit(1)
                    .get()
                    .get();

            if (result.isEmpty()) {
                throw new UsernameNotFoundException(
                        "Customer not found!"
                );
            }

            var document = result.getDocuments().get(0);

            String customerEmail = document.getString("email");
            String passwordHash = document.getString("password");
            String role = document.getString("role");
            String status = document.getString("status");

            if (customerEmail == null || passwordHash == null
                    || role == null) {

                throw new UsernameNotFoundException(
                        "Invalid customer account!"
                );
            }

            // Check temporary login lock
            Long lockUntilValue = document.getLong("lockUntil");

            long lockUntil = lockUntilValue == null
                    ? 0L
                    : lockUntilValue;

            if (lockUntil > System.currentTimeMillis()) {
                throw new LockedException(
                        "Account temporarily locked. Try again later."
                );
            }

            // Treat existing accounts without status as ACTIVE
            if (status == null) {
                status = "ACTIVE";
            }

            // Block inactive accounts
            if (!"ACTIVE".equals(status)) {
                throw new UsernameNotFoundException(
                        "Your account is inactive. Please contact administrator."
                );
            }

            return User.withUsername(customerEmail)
                    .password(passwordHash)
                    .roles(role)
                    .build();

        } catch (UsernameNotFoundException | LockedException e) {

            throw e;

        } catch (Exception e) {

            throw new UsernameNotFoundException(
                    "Unable to load customer account!", e
            );
        }
    }
}
