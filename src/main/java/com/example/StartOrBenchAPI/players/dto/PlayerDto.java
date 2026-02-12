package com.example.StartOrBenchAPI.players.dto;

import java.util.UUID;

public record PlayerDto(
        UUID playerId,
        String name,
        String team,
        String position
) {}
