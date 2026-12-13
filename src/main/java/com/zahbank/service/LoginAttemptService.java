
package com.zahbank.service;

import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.Firestore;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;

@Service
public class LoginAttemptService {

    private static final int MAX_ATTEMPTS = 3;
    private static final long LOCK_DURATION = 15 * 60 * 1000L;

    private final Firestore firestore;

    public LoginAttemptService(Firestore firestore) {
        this.firestore = firestore;
    }

    public long recordFailedAttempt(String email)
            throws ExecutionException, InterruptedException {

        var result = firestore.collection("customers")
                .whereEqualTo("email", email.trim().toLowerCase())
                .limit(1)
                .get()
                .get();

        if (result.isEmpty()) {
            return 0L;
        }

        DocumentReference document =
                result.getDocuments().get(0).getReference();

        return firestore.runTransaction(transaction -> {

            var snapshot = transaction.get(document).get();

            long now = System.currentTimeMillis();

            Long existingLock = snapshot.getLong("lockUntil");
            long lockUntil = existingLock == null ? 0L : existingLock;

            // Account is already locked
            if (lockUntil > now) {
                return lockUntil;
            }

            Long existingAttempts =
                    snapshot.getLong("failedLoginAttempts");

            int attempts = existingAttempts == null
                    ? 0
                    : existingAttempts.intValue();

            // Start a fresh attempt count after an expired lock
            if (lockUntil > 0L && lockUntil <= now) {
                attempts = 0;
            }

            attempts++;

            Map<String, Object> updates = new HashMap<>();
            updates.put("failedLoginAttempts", attempts);

            if (attempts >= MAX_ATTEMPTS) {

                long newLockUntil = now + LOCK_DURATION;

                updates.put("lockUntil", newLockUntil);

                transaction.update(document, updates);

                return newLockUntil;
            }

            updates.put("lockUntil", 0L);
            transaction.update(document, updates);

            return 0L;

        }).get();
    }

    public void resetFailedAttempts(String email)
            throws ExecutionException, InterruptedException {

        var result = firestore.collection("customers")
                .whereEqualTo("email", email.trim().toLowerCase())
                .limit(1)
                .get()
                .get();

        if (result.isEmpty()) {
            return;
        }

        DocumentReference document =
                result.getDocuments().get(0).getReference();

        Map<String, Object> updates = new HashMap<>();
        updates.put("failedLoginAttempts", 0);
        updates.put("lockUntil", 0L);

        document.update(updates).get();
    }

    public long getLockUntil(String email)
            throws ExecutionException, InterruptedException {

        var result = firestore.collection("customers")
                .whereEqualTo("email", email.trim().toLowerCase())
                .limit(1)
                .get()
                .get();

        if (result.isEmpty()) {
            return 0L;
        }

        Long lockUntil = result.getDocuments()
                .get(0)
                .getLong("lockUntil");

        return lockUntil == null ? 0L : lockUntil;
    }
}
