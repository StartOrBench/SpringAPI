package com.example.StartOrBenchAPI.users.dto;

public record GoogleUserIdentity(
        String subject,
        String email,
        String firstName,
        String lastName
) {
}
