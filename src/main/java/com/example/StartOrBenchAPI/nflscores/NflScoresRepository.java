package com.example.StartOrBenchAPI.nflscores;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;

/** Data access for the live NFL scoreboard. */
@Repository
public class NflScoresRepository {
    private final SqlLoader sqlLoader;
    private final NamedParameterJdbcTemplate namedJdbc;

    public NflScoresRepository(SqlLoader sqlLoader, NamedParameterJdbcTemplate namedJdbc) {
        this.sqlLoader = sqlLoader;
        this.namedJdbc = namedJdbc;
    }

    /**
     * Upserts each game's scoreboard row.
     * Returns number of nfl_scoreboard records written; rows the stale-poll guard skips aren't counted.
     */
    public int upsertScoreboard(List<NflScoresDto> games) {
        String sql = sqlLoader.load("/nflscores/nfl_scores_concurrent.sql");
        SqlParameterSource[] batch = games.stream().map(
                g -> new MapSqlParameterSource()
                        .addValue("gameId", g.gameId())
                        .addValue("season", g.season())
                        .addValue("week", g.week())
                        .addValue("gameDatetime", g.gameDatetime())
                        .addValue("gameState", g.gameState())
                        .addValue("gameStatus", g.gameStatus())
                        .addValue("period", g.period())
                        .addValue("gameclock", g.gameclock())
                        .addValue("homeTeam", g.homeTeam())
                        .addValue("homeScore", g.homeScore())
                        .addValue("awayTeam", g.awayTeam())
                        .addValue("awayScore", g.awayScore()))
                .toArray(SqlParameterSource[]::new);
        return Arrays.stream(namedJdbc.batchUpdate(sql, batch)).sum();
    }

    /**
     * Today's games, plus any still in progress regardless of date (so a late-finishing game stays
     * visible past local midnight). Ordered by kickoff.
     */
    public List<NflScoresDto> findToday() {
        String sql = sqlLoader.load("/nflscores/findToday.sql");
        return namedJdbc.query(sql, NflScoresDto.ROW_MAPPER);
    }

    /** All games of one season/week, ordered by kickoff; empty if the scoreboard holds none for that week. */
    public List<NflScoresDto> findByWeek(int season, int week) {
        String sql = sqlLoader.load("/nflscores/findByWeek.sql");
        return namedJdbc.query(sql, new MapSqlParameterSource().addValue("season", season).addValue("week", week),
                NflScoresDto.ROW_MAPPER);
    }
}
