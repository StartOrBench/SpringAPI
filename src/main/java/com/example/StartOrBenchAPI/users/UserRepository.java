package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.users.dto.CreateUserRequest;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class UserRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public UserRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    public Optional<UserDto> findByLoginAndPassword(String login, String password) {
        String sql = sqlLoader.load("/users/findByLoginAndPassword.sql");
        return jdbc.query(sql, UserDto.ROW_MAPPER, login, login, password)
                   .stream().findFirst();
    }

    public Optional<UserDto> createUser(CreateUserRequest request) {
        try {
            String sql = sqlLoader.load("/users/createUser.sql");
            jdbc.update(sql, request.username(), request.email(), request.firstName(), request.lastName(), request.password());
            return Optional.of(findByLoginAndPassword(request.username(), request.password()).orElseThrow());
        } catch (Exception e) {
            return Optional.empty();
        }
    }

    public boolean existsByUsernameOrEmail(String username, String email) {
        String sql = sqlLoader.load("/users/existsByUsernameOrEmail.sql");
        return !jdbc.query(sql, UserDto.ROW_MAPPER, username, email).isEmpty();
    }
}
