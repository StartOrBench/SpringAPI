package com.example.StartOrBenchAPI.stats.season.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

public record NflPlayerSeasonStatsDto(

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
        int sackFumblesLost,
        int passingAirYards,
        int passingYardsAfterCatch,
        int passingFirstDowns,
        BigDecimal passingEpa,
        int passing2ptConversions,
        BigDecimal pacr,
        BigDecimal dakota,

        // Rushing
        int carries,
        int rushingYards,
        int rushingTds,
        int rushingFumbles,
        int rushingFumblesLost,
        int rushingFirstDowns,
        BigDecimal rushingEpa,
        int rushing2ptConversions,

        // Receiving
        int receptions,
        int targets,
        int receivingYards,
        int receivingTds,
        int receivingFumbles,
        int receivingFumblesLost,
        int receivingAirYards,
        int receivingYardsAfterCatch,
        int receivingFirstDowns,
        BigDecimal receivingEpa,
        int receiving2ptConversions,
        BigDecimal racr,
        BigDecimal wopr,

        // Fantasy & shares
        int specialTeamsTds,
        BigDecimal fantasyPoints,
        BigDecimal fantasyPointsPpr,
        BigDecimal targetShare,
        BigDecimal airYardsShare,
        BigDecimal yacShare,
        BigDecimal receivingYardsShare,
        BigDecimal receivingTdsShare,
        BigDecimal receivingFirstDownShare,
        BigDecimal dom,
        BigDecimal fantasyPprShare

) {
    public static final RowMapper<NflPlayerSeasonStatsDto> ROW_MAPPER = (rs, rowNum) ->
            new NflPlayerSeasonStatsDto(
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
                    rs.getInt("sack_fumbles_lost"),
                    rs.getInt("passing_air_yards"),
                    rs.getInt("passing_yards_after_catch"),
                    rs.getInt("passing_first_downs"),
                    rs.getBigDecimal("passing_epa"),
                    rs.getInt("passing_2pt_conversions"),
                    rs.getBigDecimal("pacr"),
                    rs.getBigDecimal("dakota"),

                    // Rushing
                    rs.getInt("carries"),
                    rs.getInt("rushing_yards"),
                    rs.getInt("rushing_tds"),
                    rs.getInt("rushing_fumbles"),
                    rs.getInt("rushing_fumbles_lost"),
                    rs.getInt("rushing_first_downs"),
                    rs.getBigDecimal("rushing_epa"),
                    rs.getInt("rushing_2pt_conversions"),

                    // Receiving
                    rs.getInt("receptions"),
                    rs.getInt("targets"),
                    rs.getInt("receiving_yards"),
                    rs.getInt("receiving_tds"),
                    rs.getInt("receiving_fumbles"),
                    rs.getInt("receiving_fumbles_lost"),
                    rs.getInt("receiving_air_yards"),
                    rs.getInt("receiving_yards_after_catch"),
                    rs.getInt("receiving_first_downs"),
                    rs.getBigDecimal("receiving_epa"),
                    rs.getInt("receiving_2pt_conversions"),
                    rs.getBigDecimal("racr"),
                    rs.getBigDecimal("wopr"),

                    // Fantasy & shares
                    rs.getInt("special_teams_tds"),
                    rs.getBigDecimal("fantasy_points"),
                    rs.getBigDecimal("fantasy_points_ppr"),
                    rs.getBigDecimal("target_share"),
                    rs.getBigDecimal("air_yards_share"),
                    rs.getBigDecimal("yac_share"),
                    rs.getBigDecimal("receiving_yards_share"),
                    rs.getBigDecimal("receiving_tds_share"),
                    rs.getBigDecimal("receiving_first_down_share"),
                    rs.getBigDecimal("dom"),
                    rs.getBigDecimal("fantasy_ppr_share")
            );
}