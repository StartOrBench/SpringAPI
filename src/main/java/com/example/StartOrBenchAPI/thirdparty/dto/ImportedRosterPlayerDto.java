package com.example.StartOrBenchAPI.thirdparty.dto;

/**
 * One roster slot as reported by a third-party provider — the provider's own player id, not ours.
 * Mapping this to our internal player_id (via nfl_player_id_link) happens above this layer, once a
 * real import flow exists; this DTO deliberately doesn't know how to do that mapping itself.
 */
public record ImportedRosterPlayerDto(
        String providerPlayerId,
        boolean isStarter
) {
}
