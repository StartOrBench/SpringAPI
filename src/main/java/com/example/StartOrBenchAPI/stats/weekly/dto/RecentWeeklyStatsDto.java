package com.example.StartOrBenchAPI.stats.weekly.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;
import org.springframework.jdbc.core.RowMapper;

/**
 * One nfl_player_weekly_stats row (every {@link NflPlayerWeeklyStatsDto} field, flat in the JSON) plus the player's
 * position and full name from nfl_player_info, so a client needs no second lookup. position and fullName are nullable.
 */
public record RecentWeeklyStatsDto(
        @JsonUnwrapped NflPlayerWeeklyStatsDto stats,
        String position,
        String fullName
) {
    public static final RowMapper<RecentWeeklyStatsDto> ROW_MAPPER = (rs, rowNum) ->
            new RecentWeeklyStatsDto(
                    NflPlayerWeeklyStatsDto.ROW_MAPPER.mapRow(rs, rowNum),
                    rs.getString("position"),
                    rs.getString("full_name")
            );
}
