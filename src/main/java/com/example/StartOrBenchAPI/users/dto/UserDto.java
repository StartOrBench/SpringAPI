package com.example.StartOrBenchAPI.users.dto;

import java.sql.Timestamp;
import java.util.UUID;

/**
 * Represents a user returned from the database.
 */
public record UserDto(
        UUID Id,
        String email,
        String firstName,
        String lastName,
        String username,
        String password,
        Timestamp createdAt,
        Timestamp updatedAt
){}
