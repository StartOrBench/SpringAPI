package com.example.StartOrBenchAPI.serviceauth.dto;

public record ServiceTokenResponse(String token, long expiresInMs) {
}
