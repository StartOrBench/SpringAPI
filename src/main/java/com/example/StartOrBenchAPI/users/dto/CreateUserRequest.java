package com.example.StartOrBenchAPI.users.dto;


/**
 * Request body for registering a new user.
 */
public record CreateUserRequest(
        String username,
        String email,
        String firstName,
        String lastName,
        String password
) {
}
