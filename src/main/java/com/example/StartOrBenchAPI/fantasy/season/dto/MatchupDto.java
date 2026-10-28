package com.example.StartOrBenchAPI.fantasy.season.dto;

import org.springframework.jdbc.core.RowMapper;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

/** One game of a league week. Points and settledAt are null until the week is settled; result is P, H, A or T. */
public record MatchupDto(
        Long matchupId,
        UUID homeTeamId,
        String homeTeamName,
        UUID awayTeamId,
        String awayTeamName,
        BigDecimal homePoints,
        BigDecimal awayPoints,
        String result,
        OffsetDateTime settledAt
) {
    public static final RowMapper<MatchupDto> ROW_MAPPER = (rs, rowNum) -> new MatchupDto(
            rs.getLong("matchup_id"),
            rs.getObject("home", UUID.class),
            rs.getString("home_name"),
            rs.getObject("away", UUID.class),
            rs.getString("away_name"),
            rs.getBigDecimal("home_points"),
            rs.getBigDecimal("away_points"),
            rs.getString("result"),
            rs.getObject("settled_at", OffsetDateTime.class));
}
