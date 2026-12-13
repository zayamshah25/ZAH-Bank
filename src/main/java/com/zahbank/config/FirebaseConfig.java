
package com.zahbank.config;

import com.google.auth.oauth2.GoogleCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.cloud.firestore.Firestore;
import com.google.firebase.cloud.FirestoreClient;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.ByteArrayInputStream;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Base64;

@Configuration
public class FirebaseConfig {

    @Bean
    public Firestore firestore() throws IOException {

        if (FirebaseApp.getApps().isEmpty()) {

            String firebaseBase64 =
                    System.getenv("FIREBASE_SERVICE_ACCOUNT_BASE64");

            InputStream serviceAccount;

            if (firebaseBase64 != null && !firebaseBase64.isBlank()) {

                byte[] decodedCredentials =
                        Base64.getDecoder().decode(firebaseBase64);

                serviceAccount =
                        new ByteArrayInputStream(decodedCredentials);

            } else {

                serviceAccount =
                        new FileInputStream(
                                "secrets/firebase-service-account.json"
                        );
            }

            try (InputStream credentialsStream = serviceAccount) {

                FirebaseOptions options = FirebaseOptions.builder()
                        .setCredentials(
                                GoogleCredentials.fromStream(credentialsStream)
                        )
                        .build();

                FirebaseApp.initializeApp(options);
            }
        }

        return FirestoreClient.getFirestore();
    }
}
