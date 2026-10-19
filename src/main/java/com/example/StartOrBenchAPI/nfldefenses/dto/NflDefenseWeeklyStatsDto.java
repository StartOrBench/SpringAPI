package com.example.StartOrBenchAPI.nfldefenses.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * A defense's raw defensive stats for one week. Counts can be null when the source left them empty.
 * Points and yards allowed aren't in the stats source, so they aren't here.
 */
public record NflDefenseWeeklyStatsDto(
        UUID defId,
        String teamAbbr,
        String teamName,
        Integer season,
        Integer week,
        String opponentTeam,
        BigDecimal sacks,
        Integer sackYards,
        Integer qbHits,
        Integer interceptions,
        Integer interceptionYards,
        Integer passesDefended,
        Integer tacklesForLoss,
        Integer fumblesForced,
        Integer fumbleRecoveries,
        Integer defensiveTds,
        Integer fumbleRecoveryTds,
        Integer specialTeamsTds,
        Integer safeties,
        Integer puntBlocks,
        Integer patBlocks,
        Integer fieldGoalBlocks
) {
    public static final RowMapper<NflDefenseWeeklyStatsDto> ROW_MAPPER = (rs, rowNum) ->
            new NflDefenseWeeklyStatsDto(
                    rs.getObject("def_id", UUID.class),
                    rs.getString("team_abbr"),
                    rs.getString("team_name"),
                    rs.getInt("season"),
                    rs.getInt("week"),
                    rs.getString("opponent_team"),
                    rs.getBigDecimal("def_sacks"),
                    rs.getObject("def_sack_yards", Integer.class),
                    rs.getObject("def_qb_hits", Integer.class),
                    rs.getObject("def_interceptions", Integer.class),
                    rs.getObject("def_interception_yards", Integer.class),
                    rs.getObject("def_pass_defended", Integer.class),
                    rs.getObject("def_tackles_for_loss", Integer.class),
                    rs.getObject("def_fumbles_forced", Integer.class),
                    rs.getObject("fumble_recovery_opp", Integer.class),
                    rs.getObject("def_tds", Integer.class),
                    rs.getObject("fumble_recovery_tds", Integer.class),
                    rs.getObject("special_teams_tds", Integer.class),
                    rs.getObject("def_safeties", Integer.class),
                    rs.getObject("def_punt_blocks", Integer.class),
                    rs.getObject("def_pat_blocks", Integer.class),
                    rs.getObject("def_fg_blocks", Integer.class)
            );
}
