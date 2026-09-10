package com.example.StartOrBenchAPI.users;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.users.dto.LoginResponse;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class GoogleAuthService {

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
        return googleTokenVerifier.verify(idToken)
                .flatMap(userRepository::findOrCreateGoogleUser)
                .map(this::buildLoginResponse);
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
