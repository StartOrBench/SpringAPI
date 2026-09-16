package com.example.StartOrBenchAPI.sobUsers;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.security.UserDetailsServiceImpl;
import com.example.StartOrBenchAPI.users.UserController;
import com.example.StartOrBenchAPI.users.GoogleAuthService;
import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.LoginResponse;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(UserController.class)
@AutoConfigureMockMvc(addFilters = false)
class UserDtoControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private UserRepository repo;
    @MockitoBean private JwtUtil jwtUtil;
    @MockitoBean private PasswordEncoder passwordEncoder;
    @MockitoBean private UserDetailsServiceImpl userDetailsService;
    @MockitoBean private GoogleAuthService googleAuthService;

    private static final Timestamp NOW = Timestamp.from(Instant.now());
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private UserDto sampleUser() {
        return new UserDto(USER_ID, "john@example.com", "John", "Doe", "johndoe", "$2a$hashed", NOW, NOW);
    }

    // --- /login ---

    @Test
    void login_validCredentials_returns200WithToken() throws Exception {
        UserDto user = sampleUser();
        when(repo.findByLogin("johndoe")).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("secret", "$2a$hashed")).thenReturn(true);
        when(repo.findRolesByUserId(USER_ID)).thenReturn(List.of("ROLE_USER"));
        when(jwtUtil.generateToken(USER_ID.toString(), List.of("ROLE_USER"))).thenReturn("mock.jwt.token");

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"johndoe","password":"secret"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("mock.jwt.token"))
                .andExpect(jsonPath("$.username").value("johndoe"))
                .andExpect(jsonPath("$.email").value("john@example.com"));
    }

    @Test
    void login_invalidCredentials_returns401() throws Exception {
        when(repo.findByLogin("johndoe")).thenReturn(Optional.of(sampleUser()));
        when(passwordEncoder.matches("wrong", "$2a$hashed")).thenReturn(false);

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"johndoe","password":"wrong"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_unknownUser_returns401() throws Exception {
        when(repo.findByLogin("ghost")).thenReturn(Optional.empty());

        mockMvc.perform(post("/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"login":"ghost","password":"any"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    // --- /oauth/google ---

    @Test
    void googleLogin_validIdToken_returns200WithApplicationToken() throws Exception {
        LoginResponse response = new LoginResponse(
                "start-or-bench.jwt.token",
                USER_ID,
                "johndoe",
                "john@example.com",
                "John",
                "Doe"
        );
        when(googleAuthService.exchange("google.id.token")).thenReturn(Optional.of(response));

        mockMvc.perform(post("/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"google.id.token"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("start-or-bench.jwt.token"))
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.username").value("johndoe"))
                .andExpect(jsonPath("$.email").value("john@example.com"));
    }

    @Test
    void googleLogin_invalidIdToken_returns401() throws Exception {
        when(googleAuthService.exchange("invalid.google.token")).thenReturn(Optional.empty());

        mockMvc.perform(post("/oauth/google")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"idToken":"invalid.google.token"}
                                """))
                .andExpect(status().isUnauthorized());
    }

    // --- /register ---

    @Test
    void register_newUser_returns200() throws Exception {
        when(repo.existsByUsernameOrEmail("johndoe", "john@example.com")).thenReturn(false);
        when(repo.createUser(any())).thenReturn(Optional.of(sampleUser()));

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username":"johndoe",
                                  "email":"john@example.com",
                                  "firstName":"John",
                                  "lastName":"Doe",
                                  "password":"secret"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("johndoe"));
    }

    @Test
    void register_duplicateUser_returns409() throws Exception {
        when(repo.existsByUsernameOrEmail("johndoe", "john@example.com")).thenReturn(true);

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username":"johndoe",
                                  "email":"john@example.com",
                                  "firstName":"John",
                                  "lastName":"Doe",
                                  "password":"secret"
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void register_createFails_returns401() throws Exception {
        when(repo.existsByUsernameOrEmail(any(), any())).thenReturn(false);
        when(repo.createUser(any())).thenReturn(Optional.empty());

        mockMvc.perform(post("/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username":"johndoe",
                                  "email":"john@example.com",
                                  "firstName":"John",
                                  "lastName":"Doe",
                                  "password":"secret"
                                }
                                """))
                .andExpect(status().isUnauthorized());
    }

    // --- /user/update/{userId} ---

    @Test
    void updateUser_newUsername_returns200() throws Exception {
        when(repo.updateUser(eq(USER_ID), any())).thenReturn(Optional.of(sampleUser()));

        mockMvc.perform(put("/user/update/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email":"john@example.com",
                                  "firstName":"John",
                                  "lastName":"Doe",
                                  "username":"johndoe"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value("johndoe"));
    }

    @Test
    void updateUser_usernameTakenByAnotherUser_returns409() throws Exception {
        when(repo.updateUser(eq(USER_ID), any()))
                .thenThrow(new DuplicateKeyException("duplicate username"));

        mockMvc.perform(put("/user/update/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email":"john@example.com",
                                  "firstName":"John",
                                  "lastName":"Doe",
                                  "username":"takenname"
                                }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void updateUser_userNotFound_returns404() throws Exception {
        when(repo.updateUser(eq(USER_ID), any())).thenReturn(Optional.empty());

        mockMvc.perform(put("/user/update/" + USER_ID)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email":"john@example.com",
                                  "firstName":"John",
                                  "lastName":"Doe",
                                  "username":"johndoe"
                                }
                                """))
                .andExpect(status().isNotFound());
    }
}
