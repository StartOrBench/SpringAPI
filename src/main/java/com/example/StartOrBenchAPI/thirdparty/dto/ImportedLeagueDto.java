package com.example.StartOrBenchAPI.thirdparty.dto;

import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;

import java.util.List;

/**
 * A third-party league, translated into the shape fantasy_leagues needs — provider-agnostic, so the
 * import service and repository layer never see a provider's raw JSON. roster is the provider's slot
 * layout, or null when the provider didn't send one.
 */
public record ImportedLeagueDto(
        long externalId,
        String leagueName,
        int season,
        int rosterSize,
        int numTeams,
        Integer currentWeek,
        Long draftId,
        RosterConfig roster,
        List<ImportedTeamDto> teams
) {
}
