package com.example.StartOrBenchAPI.sobUsers;

import com.example.StartOrBenchAPI.user.UserRepository;
import com.example.StartOrBenchAPI.user.dto.CreateUserRequest;
import com.example.StartOrBenchAPI.user.dto.UserDto;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

public class SobUserRepositoryTest {

    @ExtendWith(MockitoExtension.class)
    class SobUserRepositoryTest {

        @Mock
        private JdbcTemplate jdbc;

        private UserRepository repo;

        private static final Timestamp NOW = Timestamp.from(Instant.now());
        private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

        @BeforeEach
        void setUp() {
            repo = new UserRepository(jdbc);
        }

        private UserDto sampleUser() {
            return new UserDto(USER_ID, "john@example.com", "John", "Doe", "johndoe", "secret", NOW, NOW);
        }

        // --- findByLoginAndPassword ---

        @Test
        void findByLoginAndPassword_found_returnsUser() {
            when(jdbc.query(anyString(), any(RowMapper.class), eq("johndoe"), eq("johndoe"), eq("secret")))
                    .thenReturn(List.of(sampleUser()));

            Optional<UserDto> result = repo.findByLoginAndPassword("johndoe", "secret");

            assertThat(result).isPresent();
            assertThat(result.get().username()).isEqualTo("johndoe");
            assertThat(result.get().email()).isEqualTo("john@example.com");
        }

        @Test
        void findByLoginAndPassword_notFound_returnsEmpty() {
            when(jdbc.query(anyString(), any(RowMapper.class), eq("johndoe"), eq("johndoe"), eq("wrong")))
                    .thenReturn(List.of());

            Optional<UserDto> result = repo.findByLoginAndPassword("johndoe", "wrong");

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
            CreateUserRequest request = new CreateUserRequest("johndoe", "john@example.com", "John", "Doe", "secret");

            // update() for INSERT
            when(jdbc.update(anyString(), eq("johndoe"), eq("john@example.com"), eq("John"), eq("Doe"), eq("secret")))
                    .thenReturn(1);
            // query() for the follow-up findByLoginAndPassword inside createUser
            when(jdbc.query(anyString(), any(RowMapper.class), eq("johndoe"), eq("johndoe"), eq("secret")))
                    .thenReturn(List.of(sampleUser()));

            Optional<UserDto> result = repo.createUser(request);

            assertThat(result).isPresent();
            assertThat(result.get().username()).isEqualTo("johndoe");
        }

        @Test
        void createUser_jdbcThrows_returnsEmpty() {
            CreateUserRequest request = new CreateUserRequest("johndoe", "john@example.com", "John", "Doe", "secret");

            when(jdbc.update(anyString(), eq("johndoe"), eq("john@example.com"), eq("John"), eq("Doe"), eq("secret")))
                    .thenThrow(new RuntimeException("DB error"));

            Optional<UserDto> result = repo.createUser(request);

            assertThat(result).isEmpty();
        }
    }
}
