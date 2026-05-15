package com.example.StartOrBenchAPI.nflteams.dto;

/**
 * Represents a single NFL team returned from the database.
 */
public record NflTeamDto(
        String teamKey,
        Integer teamId,
        String city,
        String nickname,
        String fullName,
        String conference,
        String division,
        Integer byeWeek,
        String headCoach,
        String offCoord,
        String defCoord,
        String stCoord,
        String offScheme,
        String defScheme,
        String color1,
        String color2,
        String color3,
        String color4,
        String logoUrl
) {}