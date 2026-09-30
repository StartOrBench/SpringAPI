package com.example.StartOrBenchAPI.thirdparty.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Body of POST /import. Which fields matter depends on provider: Sleeper needs sleeperUsername (one
 * username covers all of the user's leagues); ESPN needs espnLeagueId, swid and espnS2 (one league per
 * import). Blank account fields are filled from the user's saved profile before a client sees the request;
 * espnLeagueId never is.
 */
public record ImportRequestDto(
        @NotBlank String provider,
        String sleeperUsername,
        Long espnLeagueId,
        String swid,
        String espnS2
) {
}
