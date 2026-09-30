package com.example.StartOrBenchAPI.thirdparty.dto;

import java.util.UUID;

/** A provider's player id mapped onto ours. Exactly one of playerId / defId is set, like fantasy_rosters. */
public record ResolvedPlayerId(UUID playerId, UUID defId) {
}
