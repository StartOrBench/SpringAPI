package com.example.StartOrBenchAPI.stats.weekly.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

/** The live box-score columns of an nfl_player_weekly_stats row, as the live job sends them. */
public record NflPlayerWeeklyLiveStatsDto(
        @NotNull @JsonAlias("player_id") UUID playerId,
        @NotNull @JsonAlias("season") Integer season,
        @NotNull @JsonAlias("week") Integer week,
        @JsonAlias("completions") Integer completions,
        @JsonAlias("attempts") Integer attempts,
        @JsonAlias("passing_yards") Integer passingYards,
        @JsonAlias("passing_tds") Integer passingTds,
        @JsonAlias("passing_interceptions") Integer passingInterceptions,
        @JsonAlias("carries") Integer carries,
        @JsonAlias("rushing_yards") Integer rushingYards,
        @JsonAlias("rushing_tds") Integer rushingTds,
        @JsonAlias("receptions") Integer receptions,
        @JsonAlias("targets") Integer targets,
        @JsonAlias("receiving_yards") Integer receivingYards,
        @JsonAlias("receiving_tds") Integer receivingTds,
        @JsonAlias("fumbles_lost_total") Integer fumblesLostTotal,
        @JsonAlias("fg_made") Integer fgMade,
        @JsonAlias("fg_att") Integer fgAtt,
        @JsonAlias("fg_missed") Integer fgMissed,
        @JsonAlias("pat_made") Integer patMade,
        @JsonAlias("pat_att") Integer patAtt,
        @JsonAlias("fantasy_points_ppr") BigDecimal fantasyPointsPpr
) {}
