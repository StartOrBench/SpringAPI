package com.example.StartOrBenchAPI.nflPlayers.dto;

import java.time.LocalDate;

public record NflPlayerDto(
        Integer playerId,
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