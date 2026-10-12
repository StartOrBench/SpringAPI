package com.example.StartOrBenchAPI.fantasy.rosters.dto;

import java.util.List;
import java.util.UUID;

/**
 * The team's full set of starters: the players (QB/RB/WR/TE/K) and team defenses to start. Everyone else on
 * the roster goes to the bench. Either list may be omitted or empty.
 */
public record SetLineupDto(List<UUID> playerIds, List<UUID> defIds) {}
