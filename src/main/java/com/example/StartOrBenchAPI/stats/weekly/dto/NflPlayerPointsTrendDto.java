package com.example.StartOrBenchAPI.stats.weekly.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;

/**
 * One week of a player's fantasy scoring — the unit of a trend series.
 *
 * Deliberately narrow: the caller asked for one player by id, so the player's
 * identity isn't repeated on every point, and a trend line only needs the week,
 * who it was against, and the two scoring columns. Both point columns are
 * nullable because the weekly table leaves them empty for a player who was on
 * the roster but didn't record a stat line.
 */
public record NflPlayerPointsTrendDto(
        int season,
        int week,
        String opponentTeam,
        BigDecimal fantasyPoints,
        BigDecimal fantasyPointsPpr
) {
    public static final RowMapper<NflPlayerPointsTrendDto> ROW_MAPPER = (rs, rowNum) ->
            new NflPlayerPointsTrendDto(
                    rs.getInt("season"),
                    rs.getInt("week"),
                    rs.getString("opponent_team"),
                    rs.getBigDecimal("fantasy_points"),
                    rs.getBigDecimal("fantasy_points_ppr")
            );
}
