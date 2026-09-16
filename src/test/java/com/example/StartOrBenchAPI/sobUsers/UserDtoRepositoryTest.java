package com.example.StartOrBenchAPI.sobUsers;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.CreateUserRequest;
import com.example.StartOrBenchAPI.users.dto.GoogleUserIdentity;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class UserDtoRepositoryTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private SqlLoader sqlLoader;
    @Mock private PasswordEncoder passwordEncoder;

    private UserRepository repo;

    private static final Timestamp NOW = Timestamp.from(Instant.now());
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new UserRepository(jdbc, sqlLoader, passwordEncoder);
    }

    private UserDto sampleUser() {
        return new UserDto(USER_ID, "john@example.com", "John", "Doe", "johndoe", "$2a$hashed", NOW, NOW);
    }

    // --- findByLogin ---

    @Test
    void findByLogin_found_returnsUser() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("johndoe"), eq("johndoe")))
                .thenReturn(List.of(sampleUser()));

        Optional<UserDto> result = repo.findByLogin("johndoe");

        assertThat(result).isPresent();
        assertThat(result.get().username()).isEqualTo("johndoe");
        assertThat(result.get().email()).isEqualTo("john@example.com");
    }

    @Test
    void findByLogin_notFound_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("unknown"), eq("unknown")))
                .thenReturn(List.of());

        Optional<UserDto> result = repo.findByLogin("unknown");

        assertThat(result).isEmpty();
    }

    // --- existsByUsernameOrEmail ---

    @Test
    void existsByUsernameOrEmail_exists_returnsTrue() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("johndoe"), eq("john@example.com")))
                .thenReturn(List.of(sampleUser()));

        assertThat(repo.existsByUsernameOrEmail("johndoe", "john@example.com")).isTrue();
    }

    @Test
    void existsByUsernameOrEmail_notExists_returnsFalse() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("newuser"), eq("new@example.com")))
                .thenReturn(List.of());

        assertThat(repo.existsByUsernameOrEmail("newuser", "new@example.com")).isFalse();
    }

    // --- updateUser ---

    @Test
    void updateUser_duplicateUsername_propagatesDuplicateKeyException() {
        UserDto updated = sampleUser();
        when(jdbc.update(anyString(), eq("john@example.com"), eq("John"), eq("Doe"), eq("johndoe"), eq(USER_ID)))
                .thenThrow(new DuplicateKeyException("duplicate username"));

        assertThrows(DuplicateKeyException.class, () -> repo.updateUser(USER_ID, updated));
    }

    // --- createUser ---

    @Test
    void createUser_success_returnsUser() {
        CreateUserRequest request = new CreateUserRequest("johndoe", "john@example.com", "John", "Doe", "secret");
        String hashed = "$2a$hashed";

        when(passwordEncoder.encode("secret")).thenReturn(hashed);
        when(jdbc.update(anyString(), eq("johndoe"), eq("john@example.com"), eq("John"), eq("Doe"), eq(hashed)))
                .thenReturn(1);
        when(jdbc.query(anyString(), any(RowMapper.class), eq("johndoe"), eq("johndoe")))
                .thenReturn(List.of(sampleUser()));

        Optional<UserDto> result = repo.createUser(request);

        assertThat(result).isPresent();
        assertThat(result.get().username()).isEqualTo("johndoe");
    }

    @Test
    void createUser_jdbcThrows_returnsEmpty() {
        CreateUserRequest request = new CreateUserRequest("johndoe", "john@example.com", "John", "Doe", "secret");

        when(passwordEncoder.encode("secret")).thenReturn("$2a$hashed");
        when(jdbc.update(anyString(), anyString(), anyString(), anyString(), anyString(), anyString()))
                .thenThrow(new RuntimeException("DB error"));

        Optional<UserDto> result = repo.createUser(request);

        assertThat(result).isEmpty();
    }

    // --- findOrCreateGoogleUser ---

    @Test
    void findOrCreateGoogleUser_existingSubject_returnsExistingUserWithoutInsert() {
        GoogleUserIdentity identity = new GoogleUserIdentity(
                "google-subject-123", "john@example.com", "John", "Doe");
        when(jdbc.query(anyString(), any(RowMapper.class), eq("google-subject-123")))
                .thenReturn(List.of(sampleUser()));

        Optional<UserDto> result = repo.findOrCreateGoogleUser(identity);

        assertThat(result).contains(sampleUser());
        verify(jdbc, org.mockito.Mockito.never()).update(
                anyString(), anyString(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void findOrCreateGoogleUser_newSubject_createsUserAndAssignsDefaultRole() {
        GoogleUserIdentity identity = new GoogleUserIdentity(
                "google-subject-123", "john@example.com", "John", "Doe");
        when(jdbc.query(anyString(), any(RowMapper.class), eq("google-subject-123")))
                .thenReturn(List.of(), List.of(sampleUser()));
        when(jdbc.update(anyString(), eq("google-subject-123"), eq("john@example.com"),
                eq("John"), eq("Doe"), eq("google_google-subject-123")))
                .thenReturn(1);

        Optional<UserDto> result = repo.findOrCreateGoogleUser(identity);

        assertThat(result).contains(sampleUser());
        verify(jdbc).update(anyString(), eq(USER_ID));
    }
}
