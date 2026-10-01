package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedAccountDto;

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
}
