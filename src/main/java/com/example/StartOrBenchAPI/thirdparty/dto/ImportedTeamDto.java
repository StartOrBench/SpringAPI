package com.example.StartOrBenchAPI.thirdparty.dto;

import java.math.BigDecimal;
import java.util.List;

/** One team in a third-party league, shaped to match fantasy_team_info plus the team's roster. */
public record ImportedTeamDto(
        int providerTeamId,
        String providerUserId,
        String teamName,
        String ownerName,
        int wins,
        int losses,
        BigDecimal totPoints,
        List<ImportedRosterPlayerDto> roster
) {
}
