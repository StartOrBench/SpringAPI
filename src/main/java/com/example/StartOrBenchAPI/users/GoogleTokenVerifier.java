package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.users.dto.GoogleUserIdentity;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Optional;

@Component
public class GoogleTokenVerifier {

    private static final Logger log = LoggerFactory.getLogger(GoogleTokenVerifier.class);

    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifier(GoogleIdTokenVerifier verifier) {
        this.verifier = verifier;
    }

    public Optional<GoogleUserIdentity> verify(String idToken) {
        if (idToken == null || idToken.isBlank()) {
            log.warn("Google token verification received an empty ID token");
            return Optional.empty();
        }

        try {
            GoogleIdToken verifiedToken = verifier.verify(idToken);
            if (verifiedToken == null) {
                log.warn("Google verifier rejected the ID token");
                return Optional.empty();
            }

            GoogleIdToken.Payload payload = verifiedToken.getPayload();
            if (!Boolean.TRUE.equals(payload.getEmailVerified())
                    || isBlank(payload.getSubject())
                    || isBlank(payload.getEmail())) {
                log.warn("Verified Google token is missing a verified email or required identity claims");
                return Optional.empty();
            }

            return Optional.of(new GoogleUserIdentity(
                    payload.getSubject(),
                    payload.getEmail(),
                    claimAsString(payload, "given_name"),
                    claimAsString(payload, "family_name")
            ));
        } catch (GeneralSecurityException | IOException exception) {
            log.warn(
                    "Google token verification provider error ({}): {}",
                    exception.getClass().getSimpleName(),
                    exception.getMessage()
            );
            return Optional.empty();
        }
    }

    private String claimAsString(GoogleIdToken.Payload payload, String claimName) {
        Object claim = payload.get(claimName);
        return claim == null ? "" : claim.toString();
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
