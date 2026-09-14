package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.users.dto.GoogleUserIdentity;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Optional;

@Component
public class GoogleTokenVerifier {

    private final GoogleIdTokenVerifier verifier;

    public GoogleTokenVerifier(GoogleIdTokenVerifier verifier) {
        this.verifier = verifier;
    }

    public Optional<GoogleUserIdentity> verify(String idToken) {
        if (idToken == null || idToken.isBlank()) {
            return Optional.empty();
        }

        try {
            GoogleIdToken verifiedToken = verifier.verify(idToken);
            if (verifiedToken == null) {
                return Optional.empty();
            }

            GoogleIdToken.Payload payload = verifiedToken.getPayload();
            if (!Boolean.TRUE.equals(payload.getEmailVerified())
                    || isBlank(payload.getSubject())
                    || isBlank(payload.getEmail())) {
                return Optional.empty();
            }

            return Optional.of(new GoogleUserIdentity(
                    payload.getSubject(),
                    payload.getEmail(),
                    claimAsString(payload, "given_name"),
                    claimAsString(payload, "family_name")
            ));
        } catch (GeneralSecurityException | IOException exception) {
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
