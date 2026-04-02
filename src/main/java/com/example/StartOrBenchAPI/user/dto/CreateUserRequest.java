package com.example.StartOrBenchAPI.user.dto;

public record CreateUserRequest (
        String username,
        String email,
        String firstName,
        String lastName,
        String password
){ }
