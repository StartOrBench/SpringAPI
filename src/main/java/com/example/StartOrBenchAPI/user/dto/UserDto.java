package com.example.StartOrBenchAPI.user.dto;

import java.sql.Timestamp;
import java.util.UUID;

public record UserDto (
        UUID userId,
        String email,
        String firstName,
        String lastName,
        String username,
        String password,
        Timestamp createdAt,
        Timestamp updatedAt
){}
