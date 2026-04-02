package com.example.StartOrBenchAPI.user;

import com.example.StartOrBenchAPI.user.dto.CreateUserRequest;
import com.example.StartOrBenchAPI.user.dto.UserDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class UserRepository {
    private final JdbcTemplate jdbc;

    public UserRepository(JdbcTemplate jdbc){
        this.jdbc = jdbc;
    }

    private static final RowMapper<UserDto> USER_MAPPER = (rs, rowNum) ->
            new UserDto(
                    (UUID)rs.getObject("user_id"),
                    rs.getString("email"),
                    rs.getString("first_name"),
                    rs.getString("last_name"),
                    rs.getString("username"),
                    rs.getString("password"),
                    rs.getTimestamp("created_at"),
                    rs.getTimestamp("updated_at")
            );



    public Optional<UserDto> findByLoginAndPassword(String login, String password){
        List<UserDto> results = jdbc.query(
                "SELECT * FROM users  WHERE (username = ? OR email = ?) AND password = ?",
                USER_MAPPER,
                login,
                login,
                password
         );
        return results.stream().findFirst();
     }

     public Optional<UserDto> createUser(CreateUserRequest request){
        try{
            jdbc.update(
                    "INSERT INTO users (username, email, first_name, last_name, password) VALUES (?, ?, ?, ?, ?)",
                    request.username(), request.email(), request.firstName(), request.lastName(), request.password()
            );
            return Optional.of(findByLoginAndPassword(request.username(), request.password()).orElseThrow());
        }catch(Exception e){
            return Optional.empty();
        }

     }

    public boolean existsByUsernameOrEmail(String username, String email) {
        List<UserDto> results = jdbc.query(
                "SELECT * FROM users WHERE username = ? OR email = ?",
                USER_MAPPER,
                username, email
        );
        return !results.isEmpty();
    }
 }

