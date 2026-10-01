package com.example.StartOrBenchAPI.thirdparty.dto;

import java.util.List;

/**
 * Everything one provider account import fetched. providerUserId is the importing user's id on the
 * provider (Sleeper user_id, normalized ESPN SWID) — the team whose owner matches it is linked to them.
 */
public record ImportedAccountDto(
        String providerUserId,
        List<ImportedLeagueDto> leagues
) {
}
