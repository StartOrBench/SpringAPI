package com.example.StartOrBenchAPI.sobUsers;


import com.example.StartOrBenchAPI.sobUsers.dto.CreateSobUserRequest;
import com.example.StartOrBenchAPI.sobUsers.dto.SobUser;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class SobUserRepository {
    private final JdbcTemplate jdbc;

    public SobUserRepository(JdbcTemplate jdbc){
        this.jdbc = jdbc;
    }

    private static final RowMapper<SobUser> SOB_USER_MAPPER = (rs, rowNum) ->
            new SobUser(
                    (UUID)rs.getObject("user_id"),
                    rs.getString("email"),
                    rs.getString("first_name"),
                    rs.getString("last_name"),
                    rs.getString("username"),
                    rs.getString("password"),
                    rs.getTimestamp("created_at"),
                    rs.getTimestamp("updated_at")
            );

    /** Returns the user matching the given username or email and password, or empty if not found. */
    public Optional<SobUser> findByLoginAndPassword(String login, String password){
        List<SobUser> results = jdbc.query(
                "SELECT * FROM sob_users  WHERE (username = ? OR email = ?) AND password = ?",
                SOB_USER_MAPPER,
                login,
                login,
                password
        );
        return results.stream().findFirst();
    }

    /** Inserts a new user and returns the created record, or empty if the insert fails. */
    public Optional<SobUser> createUser(CreateSobUserRequest request){
        try{
            jdbc.update(
                    "INSERT INTO sob_users (username, email, first_name, last_name, password) VALUES (?, ?, ?, ?, ?)",
                    request.username(), request.email(), request.firstName(), request.lastName(), request.password()
            );
            return Optional.of(findByLoginAndPassword(request.username(), request.password()).orElseThrow());
        }catch(Exception e){
            return Optional.empty();
        }

    }

    /** Returns true if a user with the given username or email already exists. */
    public boolean existsByUsernameOrEmail(String username, String email) {
        List<SobUser> results = jdbc.query(
                "SELECT * FROM sob_users WHERE username = ? OR email = ?",
                SOB_USER_MAPPER,
                username, email
        );
        return !results.isEmpty();
    }
}
