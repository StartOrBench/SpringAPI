package com.example.StartOrBenchAPI.nflPlayers.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * Represents a single NFL player returned from the database.
 */
public record NflPlayerDto(
        UUID playerId,
        Integer sleeperId,
        String teamKey,
        Integer number,
        String firstName,
        String lastName,
        String fullName,
        String position,
        String posCategory,
        Boolean active,
        String status,
        String height,
        Integer weight,
        LocalDate birthdate,
        Integer experience,
        String headshotUrl
) {}