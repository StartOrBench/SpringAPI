package com.example.StartOrBenchAPI.users.dto;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;

import java.sql.Timestamp;
import java.util.List;
import java.util.UUID;

/** Full profile returned by GET /user/{userId}: the user's own info plus every league they have a team in. */
public record UserProfileDto(
        UUID id,
        String email,
        String firstName,
        String lastName,
        String username,
        Timestamp createdAt,
        Timestamp updatedAt,
        List<FantasyLeagueDto> leagues
) {
    public static UserProfileDto of(UserDto user, List<FantasyLeagueDto> leagues) {
        return new UserProfileDto(
                user.Id(),
                user.email(),
                user.firstName(),
                user.lastName(),
                user.username(),
                user.createdAt(),
                user.updatedAt(),
                leagues
        );
    }
}
