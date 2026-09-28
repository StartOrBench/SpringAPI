package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;

import java.util.Optional;

/**
 * Contract every third-party fantasy provider integration implements (Sleeper, ESPN, ...). Kept
 * deliberately small for now — one method — since the point of this interface is the shape of the
 * boundary between "provider-specific HTTP + JSON" and "everything above it," not the full surface
 * a real import will eventually need. Add methods here once a concrete implementation needs them.
 *
 * providerName() must match the value stored in fantasy_leagues.provider for that provider (e.g.
 * "SLEEPER"), since that's the column FantasyProviderClientFactory resolves clients by.
 */
public interface FantasyProviderClient {

    String providerName();

    Optional<ImportedLeagueDto> fetchLeague(String externalId, int season);
}
