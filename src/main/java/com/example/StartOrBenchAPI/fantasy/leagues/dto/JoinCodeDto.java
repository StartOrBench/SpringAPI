package com.example.StartOrBenchAPI.fantasy.leagues.dto;

/** A league's shareable invite code. Null when the commissioner hasn't generated one. */
public record JoinCodeDto(String joinCode) {}
