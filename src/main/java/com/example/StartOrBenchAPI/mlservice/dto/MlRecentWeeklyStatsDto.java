package com.example.StartOrBenchAPI.mlservice.dto;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import org.springframework.jdbc.core.RowMapper;

/**
 * ML SERVICE ONLY. One nfl_player_weekly_stats row (every {@link NflPlayerWeeklyStatsDto} field, flat in the JSON) plus
 * the player's position and full name from nfl_player_info, so the ML service needs no second lookup. position and
 * fullName are nullable.
 */
public record MlRecentWeeklyStatsDto(
        @JsonUnwrapped NflPlayerWeeklyStatsDto stats,
        String position,
        String fullName
) {
    public static final RowMapper<MlRecentWeeklyStatsDto> ROW_MAPPER = (rs, rowNum) ->
            new MlRecentWeeklyStatsDto(
                    NflPlayerWeeklyStatsDto.ROW_MAPPER.mapRow(rs, rowNum),
                    rs.getString("position"),
                    rs.getString("full_name")
            );
}
