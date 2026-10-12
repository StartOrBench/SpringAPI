package com.example.StartOrBenchAPI.sobUsers;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.CreateUserRequest;
import com.example.StartOrBenchAPI.users.dto.GoogleUserIdentity;
import com.example.StartOrBenchAPI.users.dto.ProviderAccountDto;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import com.example.StartOrBenchAPI.users.dto.UserRefDto;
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

    // --- provider accounts (third-party import) ---

    @Test
    void findProviderAccount_found_returnsAccount() {
        ProviderAccountDto account = new ProviderAccountDto("zang173", "SWID-1", "s2");
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID))).thenReturn(List.of(account));

        assertThat(repo.findProviderAccount(USER_ID)).contains(account);
    }

    @Test
    void findProviderAccount_notFound_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID))).thenReturn(List.of());

        assertThat(repo.findProviderAccount(USER_ID)).isEmpty();
    }

    @Test
    void updateSleeperUsername_userExists_returnsTrue() {
        when(jdbc.update(anyString(), eq("zang173"), eq(USER_ID))).thenReturn(1);

        assertThat(repo.updateSleeperUsername(USER_ID, "zang173")).isTrue();
    }

    @Test
    void updateSleeperUsername_takenByAnotherUser_throwsDuplicateKey() {
        when(jdbc.update(anyString(), eq("zang173"), eq(USER_ID))).thenThrow(new DuplicateKeyException("uq"));

        assertThrows(DuplicateKeyException.class, () -> repo.updateSleeperUsername(USER_ID, "zang173"));
    }

    @Test
    void updateEspnCredentials_userExists_returnsTrue() {
        when(jdbc.update(anyString(), eq("SWID-1"), eq("s2"), eq(USER_ID))).thenReturn(1);

        assertThat(repo.updateEspnCredentials(USER_ID, "SWID-1", "s2")).isTrue();
        verify(sqlLoader).load("/users/updateEspnCredentials.sql");
    }

    @Test
    void updateEspnCredentials_noSuchUser_returnsFalse() {
        when(jdbc.update(anyString(), eq("SWID-1"), eq("s2"), eq(USER_ID))).thenReturn(0);

        assertThat(repo.updateEspnCredentials(USER_ID, "SWID-1", "s2")).isFalse();
    }

    @Test
    void findRefByEmail_found_returnsIdAndUsernameOnly() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("John@Example.com")))
                .thenReturn(List.of(new UserRefDto(USER_ID, "johndoe")));

        Optional<UserRefDto> result = repo.findRefByEmail("John@Example.com");

        assertThat(result).contains(new UserRefDto(USER_ID, "johndoe"));
    }

    @Test
    void findRefByEmail_noAccount_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("nobody@example.com"))).thenReturn(List.of());

        assertThat(repo.findRefByEmail("nobody@example.com")).isEmpty();
    }
}
