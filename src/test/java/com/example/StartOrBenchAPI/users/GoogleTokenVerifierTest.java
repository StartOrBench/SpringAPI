package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.users.dto.GoogleUserIdentity;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class GoogleTokenVerifierTest {

    @Test
    void verify_validToken_returnsVerifiedIdentity() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        GoogleIdToken googleToken = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload()
                .setSubject("google-subject-123")
                .setEmail("john@example.com")
                .setEmailVerified(true)
                .set("given_name", "John")
                .set("family_name", "Doe");
        when(googleVerifier.verify("google.id.token")).thenReturn(googleToken);
        when(googleToken.getPayload()).thenReturn(payload);

        GoogleTokenVerifier verifier = new GoogleTokenVerifier(googleVerifier);

        Optional<GoogleUserIdentity> result = verifier.verify("google.id.token");

        assertTrue(result.isPresent());
        assertEquals("google-subject-123", result.get().subject());
        assertEquals("john@example.com", result.get().email());
        assertEquals("John", result.get().firstName());
        assertEquals("Doe", result.get().lastName());
    }

    @Test
    void verify_googleRejectsToken_returnsEmpty() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        when(googleVerifier.verify("invalid.token")).thenReturn(null);

        GoogleTokenVerifier verifier = new GoogleTokenVerifier(googleVerifier);

        assertTrue(verifier.verify("invalid.token").isEmpty());
    }

    @Test
    void verify_unverifiedEmail_returnsEmpty() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        GoogleIdToken googleToken = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload()
                .setSubject("google-subject-123")
                .setEmail("john@example.com")
                .setEmailVerified(false);
        when(googleVerifier.verify("google.id.token")).thenReturn(googleToken);
        when(googleToken.getPayload()).thenReturn(payload);

        GoogleTokenVerifier verifier = new GoogleTokenVerifier(googleVerifier);

        assertTrue(verifier.verify("google.id.token").isEmpty());
    }

    @Test
    void verify_missingOptionalNames_returnsEmptyNameValues() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        GoogleIdToken googleToken = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload()
                .setSubject("google-subject-123")
                .setEmail("john@example.com")
                .setEmailVerified(true);
        when(googleVerifier.verify("google.id.token")).thenReturn(googleToken);
        when(googleToken.getPayload()).thenReturn(payload);

        GoogleTokenVerifier verifier = new GoogleTokenVerifier(googleVerifier);

        Optional<GoogleUserIdentity> result = verifier.verify("google.id.token");

        assertTrue(result.isPresent());
        assertEquals("", result.get().firstName());
        assertEquals("", result.get().lastName());
    }

    @Test
    void verify_missingRequiredIdentityClaim_returnsEmpty() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        GoogleIdToken googleToken = mock(GoogleIdToken.class);
        GoogleIdToken.Payload payload = new GoogleIdToken.Payload()
                .setEmail("john@example.com")
                .setEmailVerified(true);
        when(googleVerifier.verify("google.id.token")).thenReturn(googleToken);
        when(googleToken.getPayload()).thenReturn(payload);

        GoogleTokenVerifier verifier = new GoogleTokenVerifier(googleVerifier);

        assertTrue(verifier.verify("google.id.token").isEmpty());
    }

    @Test
    void verify_providerError_returnsEmpty() throws Exception {
        GoogleIdTokenVerifier googleVerifier = mock(GoogleIdTokenVerifier.class);
        when(googleVerifier.verify("google.id.token")).thenThrow(new IOException("provider unavailable"));

        GoogleTokenVerifier verifier = new GoogleTokenVerifier(googleVerifier);

        assertTrue(verifier.verify("google.id.token").isEmpty());
    }
}
