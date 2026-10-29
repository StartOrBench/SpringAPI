package com.example.StartOrBenchAPI.nflscores;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.time.OffsetDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NflScoresRepositoryTest {

    @Mock
    private SqlLoader sqlLoader;

    @Mock
    private NamedParameterJdbcTemplate namedJdbc;

    private NflScoresRepository repo;

    private static final String SCOREBOARD_SQL = "/nflscores/nfl_scores_concurrent.sql";

    @BeforeEach
    void setUp() {
        // the "sql" handed to the template is its path, so the statement can be told apart
        lenient().when(sqlLoader.load(anyString())).thenAnswer(inv -> inv.getArgument(0));
        repo = new NflScoresRepository(sqlLoader, namedJdbc);
    }

    private static NflScoresDto game(long gameId, int period) {
        return new NflScoresDto(gameId, 2026, 4, OffsetDateTime.parse("2026-10-02T00:15Z"), "in",
                "STATUS_IN_PROGRESS", period, "14:11", "CLE", 21, "PIT", 16);
    }

    @Test
    void upsertScoreboard_bindsEveryGame() {
        when(namedJdbc.batchUpdate(eq(SCOREBOARD_SQL), any(SqlParameterSource[].class))).thenReturn(new int[]{1, 1});

        int written = repo.upsertScoreboard(List.of(game(401872964L, 4), game(401872965L, 1)));

        assertThat(written).isEqualTo(2);
        ArgumentCaptor<SqlParameterSource[]> games = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq(SCOREBOARD_SQL), games.capture());
        assertThat(games.getValue()).hasSize(2);
        SqlParameterSource first = games.getValue()[0];
        assertThat(first.getValue("gameId")).isEqualTo(401872964L);
        assertThat(first.getValue("gameDatetime")).isEqualTo(OffsetDateTime.parse("2026-10-02T00:15Z"));
        assertThat(first.getValue("period")).isEqualTo(4);
        assertThat(first.getValue("gameclock")).isEqualTo("14:11");
        assertThat(first.getValue("homeTeam")).isEqualTo("CLE");
        assertThat(first.getValue("homeScore")).isEqualTo(21);
        assertThat(first.getValue("awayTeam")).isEqualTo("PIT");
        assertThat(first.getValue("awayScore")).isEqualTo(16);
    }

    @Test
    void upsertScoreboard_stalePollsSkippedByGuard_areNotCounted() {
        when(namedJdbc.batchUpdate(eq(SCOREBOARD_SQL), any(SqlParameterSource[].class))).thenReturn(new int[]{1, 0});

        assertThat(repo.upsertScoreboard(List.of(game(401872964L, 4), game(401872965L, 1)))).isEqualTo(1);
    }

    @Test
    void findToday_returnsGamesFromTheQuery() {
        String sql = "/nflscores/findToday.sql";
        when(sqlLoader.load(sql)).thenReturn("TODAY");
        when(namedJdbc.query(eq("TODAY"), eq(NflScoresDto.ROW_MAPPER))).thenReturn(List.of(game(401872964L, 4)));

        List<NflScoresDto> games = repo.findToday();

        assertThat(games).hasSize(1);
        assertThat(games.get(0).gameId()).isEqualTo(401872964L);
    }

    @Test
    void findToday_none_returnsEmptyList() {
        when(sqlLoader.load("/nflscores/findToday.sql")).thenReturn("TODAY");
        when(namedJdbc.query(eq("TODAY"), eq(NflScoresDto.ROW_MAPPER))).thenReturn(List.of());

        assertThat(repo.findToday()).isEmpty();
    }

    @Test
    void scoreboardSql_isASingleStatement_soItCanBeBatchedPerGame() {
        // a second statement in this file makes every batch fail with "Too many update results were returned"
        String sql = new SqlLoader().load(SCOREBOARD_SQL).replaceAll("(?m)--.*$", "").trim();

        assertThat(sql.chars().filter(c -> c == ';').count()).isEqualTo(1);
        assertThat(sql).endsWith(";");
    }

    @Test
    void findByWeek_bindsSeasonAndWeekByName() {
        ArgumentCaptor<SqlParameterSource> params = ArgumentCaptor.forClass(SqlParameterSource.class);
        var g = game(7L, 0);
        when(namedJdbc.query(eq("/nflscores/findByWeek.sql"), params.capture(),
                any(org.springframework.jdbc.core.RowMapper.class))).thenReturn(List.of(g));

        assertThat(repo.findByWeek(2026, 5)).containsExactly(g);
        assertThat(params.getValue().getValue("season")).isEqualTo(2026);
        assertThat(params.getValue().getValue("week")).isEqualTo(5);
    }
}
