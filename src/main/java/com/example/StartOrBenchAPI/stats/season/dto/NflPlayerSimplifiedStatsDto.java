package com.example.StartOrBenchAPI.stats.season.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

public record NflPlayerSimplifiedStatsDto (
    // Identity
    UUID playerId,
    String team,
    Integer season,
    Integer games,

    // Passing
    Integer completions,
    Integer attempts,
    Integer passingYards,
    Integer passingTds,
    Integer passingInterceptions,
    Integer sacksSuffered,
    Integer sackYardsLost,
    Integer sackFumbles,
    Integer passingAirYards,
    Integer passingYardsAfterCatch,
    BigDecimal passingEpa,
    BigDecimal pacr,

    // Rushing
    Integer carries,
    Integer rushingYards,
    Integer rushingTds,
    Integer rushingFumbles,

    // Receiving
    Integer receptions,
    Integer receivingYards,
    Integer receivingTds,
    Integer receivingAirYards,
    Integer receivingYardsAfterCatch,

    // Fantasy & shares
    Integer specialTeamsTds,
    BigDecimal fantasyPoints,
    BigDecimal fantasyPointsPpr

) {
    public static final RowMapper<NflPlayerSimplifiedStatsDto> ROW_MAPPER = (rs, rowNum) ->
            new NflPlayerSimplifiedStatsDto(
                    // Identity
                    rs.getObject("player_id", UUID.class),
                    rs.getString("team"),
                    rs.getObject("season", Integer.class),
                    rs.getObject("games", Integer.class),

                    // Passing
                    rs.getObject("completions", Integer.class),
                    rs.getObject("attempts", Integer.class),
                    rs.getObject("passing_yards", Integer.class),
                    rs.getObject("passing_tds", Integer.class),
                    rs.getObject("passing_interceptions", Integer.class),
                    rs.getObject("sacks_suffered", Integer.class),
                    rs.getObject("sack_yards_lost", Integer.class),
                    rs.getObject("sack_fumbles", Integer.class),
                    rs.getObject("passing_air_yards", Integer.class),
                    rs.getObject("passing_yards_after_catch", Integer.class),
                    rs.getBigDecimal("passing_epa"),
                    rs.getBigDecimal("pacr"),

                    // Rushing
                    rs.getObject("carries", Integer.class),
                    rs.getObject("rushing_yards", Integer.class),
                    rs.getObject("rushing_tds", Integer.class),
                    rs.getObject("rushing_fumbles", Integer.class),

                    // Receiving
                    rs.getObject("receptions", Integer.class),
                    rs.getObject("receiving_yards", Integer.class),
                    rs.getObject("receiving_tds", Integer.class),
                    rs.getObject("receiving_air_yards", Integer.class),
                    rs.getObject("receiving_yards_after_catch", Integer.class),

                    // Fantasy & shares
                    rs.getObject("special_teams_tds", Integer.class),
                    rs.getBigDecimal("fantasy_points"),
                    rs.getBigDecimal("fantasy_points_ppr")
            );
}
