package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.users.dto.GoogleUserIdentity;
import com.example.StartOrBenchAPI.users.dto.LoginResponse;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class GoogleAuthServiceTest {

    @Mock private GoogleTokenVerifier googleTokenVerifier;
    @Mock private UserRepository userRepository;
    @Mock private JwtUtil jwtUtil;

    private GoogleAuthService service;

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final GoogleUserIdentity IDENTITY = new GoogleUserIdentity(
            "google-subject-123", "john@example.com", "John", "Doe");

    @BeforeEach
    void setUp() {
        service = new GoogleAuthService(googleTokenVerifier, userRepository, jwtUtil);
    }

    @Test
    void exchange_verifiedExistingUser_returnsApplicationJwtWithInternalUserId() {
        Timestamp now = Timestamp.from(Instant.now());
        UserDto user = new UserDto(
                USER_ID, "john@example.com", "John", "Doe", "google_google-subject-123", null, now, now);
        when(googleTokenVerifier.verify("google.id.token")).thenReturn(Optional.of(IDENTITY));
        when(userRepository.findOrCreateGoogleUser(IDENTITY)).thenReturn(Optional.of(user));
        when(userRepository.findRolesByUserId(USER_ID)).thenReturn(List.of("USER"));
        when(jwtUtil.generateToken(USER_ID.toString(), List.of("USER"))).thenReturn("app.jwt.token");

        Optional<LoginResponse> result = service.exchange("google.id.token");

        assertThat(result).isPresent();
        assertThat(result.get().token()).isEqualTo("app.jwt.token");
        assertThat(result.get().userId()).isEqualTo(USER_ID);
        assertThat(result.get().email()).isEqualTo("john@example.com");
    }

    @Test
    void exchange_invalidGoogleToken_returnsEmptyWithoutDatabaseLookup() {
        when(googleTokenVerifier.verify("invalid.token")).thenReturn(Optional.empty());

        assertThat(service.exchange("invalid.token")).isEmpty();
        verify(userRepository, never()).findOrCreateGoogleUser(IDENTITY);
        verify(jwtUtil, never()).generateToken(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyList());
    }

    @Test
    void exchange_accountCannotBeResolved_returnsEmptyWithoutMintingJwt() {
        when(googleTokenVerifier.verify("google.id.token")).thenReturn(Optional.of(IDENTITY));
        when(userRepository.findOrCreateGoogleUser(IDENTITY)).thenReturn(Optional.empty());

        assertThat(service.exchange("google.id.token")).isEmpty();
        verify(jwtUtil, never()).generateToken(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyList());
    }
}
