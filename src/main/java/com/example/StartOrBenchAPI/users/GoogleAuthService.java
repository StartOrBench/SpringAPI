package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.users.dto.LoginResponse;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class GoogleAuthService {

    private static final Logger log = LoggerFactory.getLogger(GoogleAuthService.class);

    private final GoogleTokenVerifier googleTokenVerifier;
    private final UserRepository userRepository;
    private final JwtUtil jwtUtil;

    public GoogleAuthService(GoogleTokenVerifier googleTokenVerifier,
                             UserRepository userRepository,
                             JwtUtil jwtUtil) {
        this.googleTokenVerifier = googleTokenVerifier;
        this.userRepository = userRepository;
        this.jwtUtil = jwtUtil;
    }

    public Optional<LoginResponse> exchange(String idToken) {
        var identity = googleTokenVerifier.verify(idToken);
        if (identity.isEmpty()) {
            log.warn("Google login failed during token verification");
            return Optional.empty();
        }

        var user = userRepository.findOrCreateGoogleUser(identity.get());
        if (user.isEmpty()) {
            log.error("Google login failed during internal account resolution");
            return Optional.empty();
        }

        log.info("Google login completed successfully");
        return Optional.of(buildLoginResponse(user.get()));
    }

    private LoginResponse buildLoginResponse(UserDto user) {
        List<String> roles = userRepository.findRolesByUserId(user.Id());
        String token = jwtUtil.generateToken(user.Id().toString(), roles);
        return new LoginResponse(
                token,
                user.Id(),
                user.username(),
                user.email(),
                user.firstName(),
                user.lastName()
        );
    }
}
