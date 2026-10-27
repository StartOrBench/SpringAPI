package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import java.math.BigDecimal;
import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamStandingsDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TeamInfoRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private SqlLoader sqlLoader;

    @Mock
    private NamedParameterJdbcTemplate namedJdbc;

    private TeamInfoRepository repo;

    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        // the "sql" handed to the templates is its path, so each statement can be told apart
        lenient().when(sqlLoader.load(anyString())).thenAnswer(inv -> inv.getArgument(0));
        repo = new TeamInfoRepository(jdbc, sqlLoader, namedJdbc);
    }

    private TeamInfoDto sampleTeam() {
        return new TeamInfoDto(TEAM_ID, USER_ID, 42L, BigDecimal.valueOf(100), 5, 3, "My Team", "John");
    }

    @Test
    void findById_found_returnsTeam() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(TEAM_ID)))
                .thenReturn(List.of(sampleTeam()));

        Optional<TeamInfoDto> result = repo.findById(TEAM_ID);

        assertThat(result).isPresent();
        assertThat(result.get().userTeamId()).isEqualTo(TEAM_ID);
        assertThat(result.get().userId()).isEqualTo(USER_ID);
        assertThat(result.get().leagueId()).isEqualTo(42L);
        assertThat(result.get().teamName()).isEqualTo("My Team");
    }

    @Test
    void findById_notFound_returnsEmpty() {
        UUID unknown = UUID.fromString("00000000-0000-0000-0000-000000000099");
        when(jdbc.query(anyString(), any(RowMapper.class), eq(unknown)))
                .thenReturn(List.of());

        Optional<TeamInfoDto> result = repo.findById(unknown);

        assertThat(result).isEmpty();
    }

    @Test
    void findByUserId_returnsTeams() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of(sampleTeam()));

        List<TeamInfoDto> results = repo.findByUserId(USER_ID);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).userTeamId()).isEqualTo(TEAM_ID);
    }

    @Test
    void findByUserId_noTeams_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of());

        List<TeamInfoDto> results = repo.findByUserId(USER_ID);

        assertThat(results).isEmpty();
    }

    @Test
    void findByLeagueId_returnsTeams() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(42L)))
                .thenReturn(List.of(sampleTeam()));

        List<TeamInfoDto> results = repo.findByLeagueId(42L);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).userTeamId()).isEqualTo(TEAM_ID);
    }

    @Test
    void findByLeagueId_noTeams_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(42L)))
                .thenReturn(List.of());

        List<TeamInfoDto> results = repo.findByLeagueId(42L);

        assertThat(results).isEmpty();
    }

    @Test
    void createTeam_returnsCreatedTeam() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(42L), eq("My Team"), eq(USER_ID)))
                .thenReturn(List.of(sampleTeam()));

        Optional<TeamInfoDto> result = repo.createTeam(42L, USER_ID, "My Team");

        assertThat(result).contains(sampleTeam());
    }

    @Test
    void createTeam_userNotFound_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(42L), eq("My Team"), eq(USER_ID)))
                .thenReturn(List.of());

        Optional<TeamInfoDto> result = repo.createTeam(42L, USER_ID, "My Team");

        assertThat(result).isEmpty();
    }

    // --- upsertLeagueStandings ---

    private static final String STANDINGS_SQL = "/upserts/fantasy_standings_weekly.sql";
    private static final String CURRENT_WEEK_SQL = "/upserts/fantasy_leagues_current_week.sql";

    private static TeamStandingsDto standing(long leagueId, int providerTeamId, Integer currentWeek) {
        return new TeamStandingsDto(leagueId, providerTeamId, "Team " + providerTeamId, "owner", 2, 1,
                BigDecimal.valueOf(300), currentWeek);
    }

    @Test
    void upsertLeagueStandings_upsertsEveryTeam_andSetsEachLeaguesWeekOnce() {
        when(namedJdbc.batchUpdate(eq(STANDINGS_SQL), any(SqlParameterSource[].class))).thenReturn(new int[3]);

        int upserted = repo.upsertLeagueStandings(List.of(standing(1L, 1, 4), standing(1L, 2, 4), standing(3L, 1, 5)));

        assertThat(upserted).isEqualTo(3);
        ArgumentCaptor<SqlParameterSource[]> teams = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq(STANDINGS_SQL), teams.capture());
        assertThat(teams.getValue()).hasSize(3);

        ArgumentCaptor<SqlParameterSource[]> weeks = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq(CURRENT_WEEK_SQL), weeks.capture());
        assertThat(weeks.getValue()).hasSize(2);
        assertThat(weeks.getValue()[0].getValue("leagueId")).isEqualTo(1L);
        assertThat(weeks.getValue()[0].getValue("currentWeek")).isEqualTo(4);
        assertThat(weeks.getValue()[1].getValue("leagueId")).isEqualTo(3L);
        assertThat(weeks.getValue()[1].getValue("currentWeek")).isEqualTo(5);
    }

    @Test
    void upsertLeagueStandings_rowsWithoutWeek_leaveCurrentWeekAlone() {
        when(namedJdbc.batchUpdate(eq(STANDINGS_SQL), any(SqlParameterSource[].class))).thenReturn(new int[1]);

        repo.upsertLeagueStandings(List.of(standing(1L, 1, null)));

        verify(namedJdbc, never()).batchUpdate(eq(CURRENT_WEEK_SQL), any(SqlParameterSource[].class));
    }

    @Test
    void standingsSql_isASingleStatement_soItCanBeBatchedPerTeam() {
        // a second statement in this file makes every batch fail with "Too many update results were returned"
        String sql = new SqlLoader().load(STANDINGS_SQL).replaceAll("(?m)--.*$", "").trim();

        assertThat(sql.chars().filter(c -> c == ';').count()).isEqualTo(1);
        assertThat(sql).endsWith(";");
    }

    @Test
    void isTeamOwner_bindsTeamThenUser() {
        UUID teamId = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(teamId), eq(USER_ID))).thenReturn(true);

        assertThat(repo.isTeamOwner(USER_ID, teamId)).isTrue();
    }

    @Test
    void isTeamOwner_notTheOwner_returnsFalse() {
        UUID teamId = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(teamId), eq(USER_ID))).thenReturn(false);

        assertThat(repo.isTeamOwner(USER_ID, teamId)).isFalse();
    }

    @Test
    void findByUserIdAndLeagueId_found() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID), eq(42L))).thenReturn(List.of(sampleTeam()));

        assertThat(repo.findByUserIdAndLeagueId(USER_ID, 42L)).contains(sampleTeam());
    }

    @Test
    void findByUserIdAndLeagueId_noTeamInThatLeague_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID), eq(42L))).thenReturn(List.of());

        assertThat(repo.findByUserIdAndLeagueId(USER_ID, 42L)).isEmpty();
    }
}
