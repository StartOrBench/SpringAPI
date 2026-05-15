package com.example.StartOrBenchAPI.nflteams;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import com.example.StartOrBenchAPI.nflplayers.enums.NflPosition;
import com.example.StartOrBenchAPI.nflteams.dto.NflTeamDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class NflTeamRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflTeamRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    private static final RowMapper<NflTeamDto> NFL_TEAM_MAPPER = (rs, rowNum) ->
            new NflTeamDto(
                    rs.getString("team_key"),
                    (Integer) rs.getObject("team_id"),
                    rs.getString("city"),
                    rs.getString("nickname"),
                    rs.getString("full_name"),
                    rs.getString("conference"),
                    rs.getString("division"),
                    (Integer) rs.getObject("bye_week"),
                    rs.getString("head_coach"),
                    rs.getString("off_coord"),
                    rs.getString("def_coord"),
                    rs.getString("st_coord"),
                    rs.getString("off_scheme"),
                    rs.getString("def_scheme"),
                    rs.getString("color1"),
                    rs.getString("color2"),
                    rs.getString("color3"),
                    rs.getString("color4"),
                    rs.getString("logo_url")
            );

    private static final RowMapper<NflPlayerSummaryDto> NFL_PLAYER_SUMMARY_MAPPER = (rs, rowNum) ->
            new NflPlayerSummaryDto(
                    UUID.fromString(rs.getString("player_id")),
                    rs.getString("full_name"),
                    rs.getString("position"),
                    rs.getBigDecimal("avg_fantasy_points"),
                    rs.getBigDecimal("total_fantasy_points"),
                    rs.getBigDecimal("projected_fantasy_points"),
                    rs.getBigDecimal("prev_week_fantasy_points")
            );

    public Optional<NflTeamDto> findByTeamKey(String teamKey) {
        String sql = sqlLoader.load("/nflteams/findByTeamKey.sql");
        return jdbc.query(sql, NFL_TEAM_MAPPER, teamKey)
                   .stream().findFirst();
    }

    public List<NflPlayerSummaryDto> getNflRosterPositionStatsSummary(String teamKey, NflPosition position) {
        String sql = sqlLoader.load("/nflteams/getRosterPositionStatsSummary.sql");
        return jdbc.query(sql, NFL_PLAYER_SUMMARY_MAPPER, teamKey, position.toString());
    }

    public List<NflPlayerSummaryDto> getNflRosterStatsSummary(String teamKey) {
        String sql = sqlLoader.load("/nflteams/getRosterStatsSummary.sql");
        return jdbc.query(sql, NFL_PLAYER_SUMMARY_MAPPER, teamKey);
    }
}
