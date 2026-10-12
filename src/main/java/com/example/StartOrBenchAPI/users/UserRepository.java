package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.users.dto.CreateUserRequest;
import com.example.StartOrBenchAPI.users.dto.GoogleUserIdentity;
import com.example.StartOrBenchAPI.users.dto.ProviderAccountDto;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import com.example.StartOrBenchAPI.users.dto.UserRefDto;
import org.springframework.dao.DuplicateKeyException;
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

    /** Returns the id and username of the user with this email (case-insensitive), or empty if none. */
    public Optional<UserRefDto> findRefByEmail(String email) {
        String sql = sqlLoader.load("/users/findRefByEmail.sql");
        return jdbc.query(sql, UserRefDto.ROW_MAPPER, email).stream().findFirst();
    }

    /** Returns the user matching the given id, or empty if not found. */
    public Optional<UserDto> findById(UUID userId) {
        String sql = sqlLoader.load("/users/findById.sql");
        return jdbc.query(sql, UserDto.ROW_MAPPER, userId)
                   .stream().findFirst();
    }

    /**
     * Updates a user's profile fields and returns the updated record, or empty if the user doesn't exist.
     *
     * @throws DuplicateKeyException if another user already has the given username (unique constraint).
     */
    public Optional<UserDto> updateUser(UUID userId, UserDto updatedUser) {
        String sql = sqlLoader.load("/users/updateUser.sql");
        int rowsUpdated = jdbc.update(sql,
                updatedUser.email(),
                updatedUser.firstName(),
                updatedUser.lastName(),
                updatedUser.username(),
                userId);
        return rowsUpdated == 1 ? findById(userId) : Optional.empty();
    }

    /** Returns the third-party accounts the user has linked (Sleeper username, ESPN cookies), or empty if no such user. */
    public Optional<ProviderAccountDto> findProviderAccount(UUID userId) {
        String sql = sqlLoader.load("/users/findProviderAccount.sql");
        return jdbc.query(sql, ProviderAccountDto.ROW_MAPPER, userId)
                   .stream().findFirst();
    }

    /**
     * Saves the user's Sleeper username. Returns false if the user doesn't exist.
     *
     * @throws DuplicateKeyException if another user already linked that Sleeper account (unique constraint).
     */
    public boolean updateSleeperUsername(UUID userId, String sleeperUsername) {
        String sql = sqlLoader.load("/users/updateSleeperUsername.sql");
        return jdbc.update(sql, sleeperUsername, userId) == 1;
    }

    /**
     * Saves the user's ESPN cookies, which the Python pipeline reuses to refresh their ESPN leagues daily.
     * Returns false if the user doesn't exist.
     *
     * @throws DuplicateKeyException if another user already linked that ESPN account (unique constraint).
     */
    public boolean updateEspnCredentials(UUID userId, String espnSwid, String espnS2) {
        String sql = sqlLoader.load("/users/updateEspnCredentials.sql");
        return jdbc.update(sql, espnSwid, espnS2, userId) == 1;
    }

    /** Returns every league the given user has a team in. */
    public List<FantasyLeagueDto> findLeaguesByUserId(UUID userId) {
        String sql = sqlLoader.load("/users/findLeaguesByUserId.sql");
        return jdbc.query(sql, FantasyLeagueDto.ROW_MAPPER, userId);
    }

    /** Returns the role names assigned to the given user. */
    public List<String> findRolesByUserId(UUID userId) {
        String sql = sqlLoader.load("/users/findRolesByUserId.sql");
        return jdbc.queryForList(sql, String.class, userId);
    }

    /** Inserts a new user with a hashed password, assigns USER, and returns the created record. */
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

    /** Finds the internal account for a Google identity, creating it on first login. */
    public Optional<UserDto> findOrCreateGoogleUser(GoogleUserIdentity identity) {
        Optional<UserDto> existing = findByGoogleSubject(identity.subject());
        if (existing.isPresent()) {
            return existing;
        }

        try {
            String username = "google_" + identity.subject();
            String sql = sqlLoader.load("/users/createGoogleUser.sql");
            int inserted = jdbc.update(
                    sql,
                    identity.subject(),
                    identity.email(),
                    identity.firstName(),
                    identity.lastName(),
                    username
            );

            Optional<UserDto> user = findByGoogleSubject(identity.subject());
            if (inserted == 1) {
                user.ifPresent(created -> assignDefaultRole(created.Id()));
            }
            return user;
        } catch (Exception exception) {
            return Optional.empty();
        }
    }

    private Optional<UserDto> findByGoogleSubject(String googleSubject) {
        String sql = sqlLoader.load("/users/findByGoogleSubject.sql");
        return jdbc.query(sql, UserDto.ROW_MAPPER, googleSubject)
                .stream()
                .findFirst();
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
