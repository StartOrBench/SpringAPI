package com.example.StartOrBenchAPI.serviceauth.dto;

/**
 * timestamp: epoch millis the signature was computed at.
 * signature: hex-encoded HMAC-SHA256(STATS_SERVICE_KEY, String.valueOf(timestamp)).
 */
public record ServiceTokenRequest(long timestamp, String signature) {
}
