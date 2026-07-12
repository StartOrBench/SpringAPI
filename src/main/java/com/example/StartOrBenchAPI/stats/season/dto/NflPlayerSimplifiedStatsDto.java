package com.example.StartOrBenchAPI.stats.season.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

public record NflPlayerSimplifiedStatsDto (
    // Identity
    UUID playerId,
    String team,
    int season,
    int games,

    // Passing
    int completions,
    int attempts,
    int passingYards,
    int passingTds,
    int passingInterceptions,
    int sacksSuffered,
    int sackYardsLost,
    int sackFumbles,
    int passingAirYards,
    int passingYardsAfterCatch,
    BigDecimal passingEpa,
    BigDecimal pacr,
    BigDecimal dakota,

    // Rushing
    int carries,
    int rushingYards,
    int rushingTds,
    int rushingFumbles,

    // Receiving
    int receptions,
    int receivingYards,
    int receivingTds,
    int receivingAirYards,
    int receivingYardsAfterCatch,

    // Fantasy & shares
    int specialTeamsTds,
    BigDecimal fantasyPoints,
    BigDecimal fantasyPointsPpr

) {
    public static final RowMapper<NflPlayerSimplifiedStatsDto> ROW_MAPPER = (rs, rowNum) ->
            new NflPlayerSimplifiedStatsDto(
                    // Identity
                    rs.getObject("player_id", UUID.class),
                    rs.getString("team"),
                    rs.getInt("season"),
                    rs.getInt("games"),

                    // Passing
                    rs.getInt("completions"),
                    rs.getInt("attempts"),
                    rs.getInt("passing_yards"),
                    rs.getInt("passing_tds"),
                    rs.getInt("passing_interceptions"),
                    rs.getInt("sacks_suffered"),
                    rs.getInt("sack_yards_lost"),
                    rs.getInt("sack_fumbles"),
                    rs.getInt("passing_air_yards"),
                    rs.getInt("passing_yards_after_catch"),
                    rs.getBigDecimal("passing_epa"),
                    rs.getBigDecimal("pacr"),
                    rs.getBigDecimal("dakota"),

                    // Rushing
                    rs.getInt("carries"),
                    rs.getInt("rushing_yards"),
                    rs.getInt("rushing_tds"),
                    rs.getInt("rushing_fumbles"),

                    // Receiving
                    rs.getInt("receptions"),
                    rs.getInt("receiving_yards"),
                    rs.getInt("receiving_tds"),
                    rs.getInt("receiving_air_yards"),
                    rs.getInt("receiving_yards_after_catch"),

                    // Fantasy & shares
                    rs.getInt("special_teams_tds"),
                    rs.getBigDecimal("fantasy_points"),
                    rs.getBigDecimal("fantasy_points_ppr")
            );
}
