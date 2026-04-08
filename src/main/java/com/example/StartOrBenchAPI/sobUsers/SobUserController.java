package com.example.StartOrBenchAPI.sobUsers;


import com.example.StartOrBenchAPI.sobUsers.dto.CreateSobUserRequest;
import com.example.StartOrBenchAPI.sobUsers.dto.LoginRequest;
import com.example.StartOrBenchAPI.sobUsers.dto.SobUser;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("")
public class SobUserController {
    private final SobUserRepository repo;

    public SobUserController(SobUserRepository repo){
        this.repo = repo;
    }

    /**
     * POST /login — authenticates a user by username or email + password.
     * Returns 200 with the user on success, or 500 if credentials don't match.
     */
    @PostMapping("/login")
    public ResponseEntity<SobUser> login(@RequestBody LoginRequest body){
        String login = body.login();
        String password =  body.password();
        return repo.findByLoginAndPassword(login, password)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(500).build());
    }

    /**
     * POST /register — creates a new user.
     * Returns 409 if the username or email is already taken, or 401 if the insert fails.
     */
    @PostMapping("/register")
    public ResponseEntity<SobUser>register(@RequestBody CreateSobUserRequest body){
        if (repo.existsByUsernameOrEmail(body.username(), body.email())) {
            return ResponseEntity.status(409).build();
        }
        return repo.createUser(body)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.status(401).build());
    }
}
