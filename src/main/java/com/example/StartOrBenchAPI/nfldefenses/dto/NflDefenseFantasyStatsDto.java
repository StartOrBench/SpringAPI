package com.example.StartOrBenchAPI.nfldefenses.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

/** A defense's fantasy D/ST line for one week (nfl_defense_weekly_stats, from Sleeper); fantasyPointsPpr is what the app shows. */
public record NflDefenseFantasyStatsDto(
        String teamAbbr,
        UUID defId,
        Integer season,
        Integer week,
        String opponentTeam,
        Integer pointsAllowed,
        Integer yardsAllowed,
        BigDecimal sacks,
        Integer sackYards,
        Integer qbHits,
        Integer interceptions,
        Integer fumblesForced,
        Integer fumbleRecoveries,
        Integer defTds,
        Integer specialTeamsTds,
        Integer safeties,
        Integer blockedKicks,
        BigDecimal fantasyPointsPpr
) {
    public static final RowMapper<NflDefenseFantasyStatsDto> ROW_MAPPER = (rs, rowNum) ->
            new NflDefenseFantasyStatsDto(
                    rs.getString("team_abbr"),
                    rs.getObject("def_id", UUID.class),
                    rs.getObject("season", Integer.class),
                    rs.getObject("week", Integer.class),
                    rs.getString("opponent_team"),
                    rs.getObject("points_allowed", Integer.class),
                    rs.getObject("yards_allowed", Integer.class),
                    rs.getBigDecimal("sacks"),
                    rs.getObject("sack_yards", Integer.class),
                    rs.getObject("qb_hits", Integer.class),
                    rs.getObject("interceptions", Integer.class),
                    rs.getObject("fumbles_forced", Integer.class),
                    rs.getObject("fumble_recoveries", Integer.class),
                    rs.getObject("def_tds", Integer.class),
                    rs.getObject("special_teams_tds", Integer.class),
                    rs.getObject("safeties", Integer.class),
                    rs.getObject("blocked_kicks", Integer.class),
                    rs.getBigDecimal("fantasy_points_ppr")
            );
}
