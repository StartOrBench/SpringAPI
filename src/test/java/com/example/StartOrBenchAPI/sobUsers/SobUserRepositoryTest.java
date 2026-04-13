package com.example.StartOrBenchAPI.sobUsers;

import com.example.StartOrBenchAPI.sobUsers.dto.CreateSobUserRequest;
import com.example.StartOrBenchAPI.sobUsers.dto.SobUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SobUserRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    private SobUserRepository repo;

    private static final Timestamp NOW = Timestamp.from(Instant.now());
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        repo = new SobUserRepository(jdbc);
    }

    private SobUser sampleUser() {
        return new SobUser(USER_ID, "john@example.com", "John", "Doe", "johndoe", "secret", NOW, NOW);
    }

    // --- findByLoginAndPassword ---

    @Test
    void findByLoginAndPassword_found_returnsUser() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("johndoe"), eq("johndoe"), eq("secret")))
                .thenReturn(List.of(sampleUser()));

        Optional<SobUser> result = repo.findByLoginAndPassword("johndoe", "secret");

        assertThat(result).isPresent();
        assertThat(result.get().username()).isEqualTo("johndoe");
        assertThat(result.get().email()).isEqualTo("john@example.com");
    }

    @Test
    void findByLoginAndPassword_notFound_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("johndoe"), eq("johndoe"), eq("wrong")))
                .thenReturn(List.of());

        Optional<SobUser> result = repo.findByLoginAndPassword("johndoe", "wrong");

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

    // --- createUser ---

    @Test
    void createUser_success_returnsUser() {
        CreateSobUserRequest request = new CreateSobUserRequest("johndoe", "john@example.com", "John", "Doe", "secret");

        when(jdbc.update(anyString(), eq("johndoe"), eq("john@example.com"), eq("John"), eq("Doe"), eq("secret")))
                .thenReturn(1);
        when(jdbc.query(anyString(), any(RowMapper.class), eq("johndoe"), eq("johndoe"), eq("secret")))
                .thenReturn(List.of(sampleUser()));

        Optional<SobUser> result = repo.createUser(request);

        assertThat(result).isPresent();
        assertThat(result.get().username()).isEqualTo("johndoe");
    }

    @Test
    void createUser_jdbcThrows_returnsEmpty() {
        CreateSobUserRequest request = new CreateSobUserRequest("johndoe", "john@example.com", "John", "Doe", "secret");

        when(jdbc.update(anyString(), eq("johndoe"), eq("john@example.com"), eq("John"), eq("Doe"), eq("secret")))
                .thenThrow(new RuntimeException("DB error"));

        Optional<SobUser> result = repo.createUser(request);

        assertThat(result).isEmpty();
    }
}
