package com.example.StartOrBenchAPI.thirdparty.dto;

import java.util.List;

/** One team in a third-party league, shaped to match what fantasy_leagues_import.sql expects per team. */
public record ImportedTeamDto(
        String providerTeamId,
        String teamName,
        String ownerName,
        List<ImportedRosterPlayerDto> roster
) {
}
