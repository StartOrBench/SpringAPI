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
}
