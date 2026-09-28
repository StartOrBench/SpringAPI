package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.users.dto.CreateUserRequest;
import com.example.StartOrBenchAPI.users.dto.GoogleLoginRequest;
import com.example.StartOrBenchAPI.users.dto.LoginRequest;
import com.example.StartOrBenchAPI.users.dto.LoginResponse;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import com.example.StartOrBenchAPI.users.dto.UserProfileDto;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("")
public class UserController {

    private final UserRepository repo;
    private final JwtUtil jwtUtil;
    private final PasswordEncoder passwordEncoder;
    private final GoogleAuthService googleAuthService;

    public UserController(UserRepository repo, JwtUtil jwtUtil, PasswordEncoder passwordEncoder,
                          GoogleAuthService googleAuthService) {
        this.repo = repo;
        this.jwtUtil = jwtUtil;
        this.passwordEncoder = passwordEncoder;
        this.googleAuthService = googleAuthService;
    }

    /**
     * POST /login — authenticates a user by username or email + password.
     * Returns 200 with a JWT and basic user info on success, or 401 on bad credentials.
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@RequestBody LoginRequest body) {
        return repo.findByLogin(body.login())
                .filter(user -> user.password() != null
                        && passwordEncoder.matches(body.password(), user.password()))
                .map(user -> {
                    List<String> roles = repo.findRolesByUserId(user.Id());
                    String token = jwtUtil.generateToken(user.Id().toString(), roles);
                    return ResponseEntity.ok(new LoginResponse(
                            token,
                            user.Id(),
                            user.username(),
                            user.email(),
                            user.firstName(),
                            user.lastName()
                    ));
                })
                .orElse(ResponseEntity.status(401).build());
    }

    @PostMapping("/oauth/google")
    public ResponseEntity<LoginResponse> googleLogin(@RequestBody GoogleLoginRequest body) {
        return googleAuthService.exchange(body.idToken())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(401).build());
    }

    /**
     * POST /register — creates a new user.
     * Returns 409 if the username or email is already taken, or 401 if the insert fails.
     */
    @PostMapping("/register")
    public ResponseEntity<UserDto> register(@RequestBody CreateUserRequest body) {
        if (repo.existsByUsernameOrEmail(body.username(), body.email())) {
            return ResponseEntity.status(409).build();
        }
        return repo.createUser(body)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(401).build());
    }

    /**
     * GET /user/{userId} — get a user profile, including every league they have a team in.
     * Returns 200 with the profile, or 404 if not found.
     */
    @GetMapping("/user/{userId}")
    public ResponseEntity<UserProfileDto> getUserInfo(@PathVariable UUID userId) {
        return repo.findById(userId)
                .map(user -> UserProfileDto.of(user, repo.findLeaguesByUserId(userId)))
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * PUT /user/update/{userId} — update a user's profile fields.
     * Returns 200 with the updated user, 409 if the username is already taken by another user,
     * or 404 if not found.
     * Ownership check: only the account owner (or an ADMIN) may update a profile — see the
     * commented example in FantasyRosterController for the pattern this follows.
     */
    @PutMapping("/user/update/{userId}")
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == principal")
    public ResponseEntity<UserDto> updateUser(@AuthenticationPrincipal String principal,
                                               @PathVariable UUID userId,
                                               @RequestBody UserDto updatedUserBody) {
        try {
            return repo.updateUser(userId, updatedUserBody)
                    .map(ResponseEntity::ok)
                    .orElse(ResponseEntity.notFound().build());
        } catch (DuplicateKeyException e) {
            return ResponseEntity.status(409).build();
        }
    }






}
