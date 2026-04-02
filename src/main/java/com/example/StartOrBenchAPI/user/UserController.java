package com.example.StartOrBenchAPI.user;

import com.example.StartOrBenchAPI.user.dto.CreateUserRequest;
import com.example.StartOrBenchAPI.user.dto.LoginRequest;
import com.example.StartOrBenchAPI.user.dto.UserDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("")
public class UserController {

    private final UserRepository repo;

    public UserController (UserRepository repo) {
        this.repo = repo;
    }

    @PostMapping("/login")
    public ResponseEntity<UserDto>login(@RequestBody LoginRequest body){
        String login = body.login();
        String password =  body.password();
        return repo.findByLoginAndPassword(login, password)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(500).build());
    }

    @PostMapping("/register")
    public ResponseEntity<UserDto>register(@RequestBody CreateUserRequest body){
        if (repo.existsByUsernameOrEmail(body.username(), body.email())) {
            return ResponseEntity.status(409).build();
        }
        return repo.createUser(body)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(401).build());
    }

}