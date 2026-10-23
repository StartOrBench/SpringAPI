package com.example.StartOrBenchAPI.nfldefenses.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/** One nfl_defense_weekly_stats row (V24) as the live job sends it (Sleeper D/ST, snake_case keys). */
public record NflDefenseLiveStatsDto(
        @NotNull @JsonAlias("def_id") UUID defId,
        @NotNull @JsonAlias("season") Integer season,
        @NotNull @JsonAlias("week") Integer week,
        @JsonAlias("opponent_team") String opponentTeam,
        @JsonAlias("points_allowed") Integer pointsAllowed,
        @JsonAlias("yards_allowed") Integer yardsAllowed,
        @JsonAlias("sacks") BigDecimal sacks,
        @JsonAlias("sack_yards") Integer sackYards,
        @JsonAlias("qb_hits") Integer qbHits,
        @JsonAlias("interceptions") Integer interceptions,
        @JsonAlias("fumbles_forced") Integer fumblesForced,
        @JsonAlias("fumble_recoveries") Integer fumbleRecoveries,
        @JsonAlias("def_tds") Integer defTds,
        @JsonAlias("special_teams_tds") Integer specialTeamsTds,
        @JsonAlias("safeties") Integer safeties,
        @JsonAlias("blocked_kicks") Integer blockedKicks,
        @JsonAlias("fantasy_points_ppr") BigDecimal fantasyPointsPpr
) {}
