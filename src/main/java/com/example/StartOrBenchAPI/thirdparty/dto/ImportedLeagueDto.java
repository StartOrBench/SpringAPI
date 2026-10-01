package com.example.StartOrBenchAPI.thirdparty.dto;

import java.util.List;

/**
 * A third-party league, translated into the shape fantasy_leagues needs — provider-agnostic, so the
 * import service and repository layer never see a provider's raw JSON.
 */
public record ImportedLeagueDto(
        long externalId,
        String leagueName,
        int season,
        int rosterSize,
        int numTeams,
        Integer currentWeek,
        Long draftId,
        String leagueRulesJson,
        List<ImportedTeamDto> teams
) {
}
