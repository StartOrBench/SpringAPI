package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedAccountDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedGameDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;

import java.util.List;

/**
 * Contract every third-party fantasy provider integration implements (Sleeper, ESPN, ...). It marks the
 * boundary between "provider-specific HTTP + JSON" and everything above it: implementations fetch and
 * translate, and never touch the database.
 *
 * providerName() must match the value stored in fantasy_leagues.provider for that provider (lowercase,
 * e.g. "sleeper"), since that's the column FantasyProviderClientFactory resolves clients by and the Python
 * pipeline filters on.
 */
public interface FantasyProviderClient {

    String providerName();

    /** Fetches every league the request covers for the season. The request is already filled from the profile. */
    ImportedAccountDto fetchAccount(ImportRequestDto request, int season);

    /**
     * The league's regular-season games, paired the way the pipeline's matchups job pairs them
     * (fantasy_matchups.py), so its next run finds nothing to change. Playoff weeks are left out.
     */
    List<ImportedGameDto> fetchSchedule(ImportRequestDto request, ImportedLeagueDto league);
}
