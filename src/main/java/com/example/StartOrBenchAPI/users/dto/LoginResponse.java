package com.example.StartOrBenchAPI.users.dto;

import java.util.UUID;

public record LoginResponse(
        String token,
        UUID userId,
        String username,
        String email,
        String firstName,
        String lastName
) {}
