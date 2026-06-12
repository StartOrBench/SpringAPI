package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.users.dto.CreateUserRequest;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class UserRepository {

    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;
    private final PasswordEncoder passwordEncoder;

    public UserRepository(JdbcTemplate jdbc, SqlLoader sqlLoader, PasswordEncoder passwordEncoder) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
        this.passwordEncoder = passwordEncoder;
    }

    /** Returns the user matching the given login (username or email), or empty if not found. */
    public Optional<UserDto> findByLogin(String login) {
        String sql = sqlLoader.load("/users/findByUsername.sql");
        return jdbc.query(sql, UserDto.ROW_MAPPER, login, login)
                   .stream().findFirst();
    }

    /** Returns the role names assigned to the given user. */
    public List<String> findRolesByUserId(UUID userId) {
        String sql = sqlLoader.load("/users/findRolesByUserId.sql");
        return jdbc.queryForList(sql, String.class, userId);
    }

    /** Inserts a new user with a hashed password, assigns ROLE_USER, and returns the created record. */
    public Optional<UserDto> createUser(CreateUserRequest request) {
        try {
            String hashedPassword = passwordEncoder.encode(request.password());
            String sql = sqlLoader.load("/users/createUser.sql");
            jdbc.update(sql, request.username(), request.email(), request.firstName(), request.lastName(), hashedPassword);
            Optional<UserDto> created = findByLogin(request.username());
            created.ifPresent(user -> assignDefaultRole(user.Id()));
            return created;
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    /** Returns true if a user with the given username or email already exists. */
    public boolean existsByUsernameOrEmail(String username, String email) {
        String sql = sqlLoader.load("/users/existsByUsernameOrEmail.sql");
        return !jdbc.query(sql, UserDto.ROW_MAPPER, username, email).isEmpty();
    }

    private void assignDefaultRole(UUID userId) {
        String sql = sqlLoader.load("/users/assignDefaultRole.sql");
        jdbc.update(sql, userId);
    }
}
