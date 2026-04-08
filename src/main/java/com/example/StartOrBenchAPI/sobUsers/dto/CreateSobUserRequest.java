package com.example.StartOrBenchAPI.sobUsers.dto;


/**
 * Request body for registering a new user.
 */
public record CreateSobUserRequest(
        String username,
        String email,
        String firstName,
        String lastName,
        String password
) {
}
