package com.example.StartOrBenchAPI.thirdparty.dto;

import java.util.List;

/**
 * A third-party league, translated into the shape fantasy_leagues_import.sql needs — provider-
 * agnostic, so the import service and repository layer never see a provider's raw JSON.
 */
public record ImportedLeagueDto(
        String externalId,
        String leagueName,
        int season,
        List<ImportedTeamDto> teams
) {
}
