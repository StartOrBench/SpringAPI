package com.example.StartOrBenchAPI.sobUsers.dto;

/**
 * Request body for logging in. {@code login} accepts either a username or email.
 */
public record LoginRequest (
        String login,
        String password
){

}
