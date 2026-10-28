package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedRosterPlayerDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedTeamDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ResolvedPlayerId;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ThirdPartyImportRepositoryTest {

    private static final String INSERT_LEAGUE = "/thirdparty/import/insertLeague.sql";
    private static final String FIND_LEAGUE_ID = "/thirdparty/import/findLeagueId.sql";
    private static final String UNLINK_USER = "/thirdparty/import/unlinkUser.sql";
    private static final String UPSERT_TEAM = "/thirdparty/import/upsertTeam.sql";
    private static final String CLEAR_ROSTER = "/upserts/fantasy_rosters_clear.sql";
    private static final String INSERT_ROSTER = "/upserts/fantasy_rosters_insert.sql";

    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID PLAYER_A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID PLAYER_B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID DEF_DAL = UUID.fromString("00000000-0000-0000-0000-0000000000da");
    private static final UUID ROSTER_1 = UUID.fromString("00000000-0000-0000-0000-000000000101");
    private static final UUID ROSTER_2 = UUID.fromString("00000000-0000-0000-0000-000000000102");

    @Mock private JdbcTemplate jdbc;
    @Mock private NamedParameterJdbcTemplate namedJdbc;
    @Mock private SqlLoader sqlLoader;

    private ThirdPartyImportRepository repo;

    @BeforeEach
    void setUp() {
        // the "sql" handed to the templates is its path, so each statement can be told apart
        when(sqlLoader.load(anyString())).thenAnswer(inv -> inv.getArgument(0));
        repo = new ThirdPartyImportRepository(jdbc, namedJdbc, sqlLoader, new ObjectMapper());
    }

    // --- resolvePlayers ---

    @SuppressWarnings("unchecked")
    private void stubLinks(String sqlPath, List<Map.Entry<Long, UUID>> links) {
        when(namedJdbc.query(eq(sqlPath), any(SqlParameterSource.class), any(RowMapper.class))).thenReturn(links);
    }

    @SuppressWarnings("unchecked")
    private void stubDefenses() {
        when(jdbc.query(eq("/thirdparty/findDefenses.sql"), any(RowMapper.class)))
                .thenReturn(List.of(Map.entry("DAL", DEF_DAL)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolvePlayers_sleeper_mapsNumericIdsThroughSleeperIdAndAbbreviationsThroughDefenses() {
        stubLinks("/thirdparty/resolveSleeperIds.sql", List.of(Map.entry(4046L, PLAYER_A), Map.entry(6794L, PLAYER_B)));
        stubDefenses();

        Map<String, ResolvedPlayerId> resolved = repo.resolvePlayers("sleeper", List.of("4046", "6794", "DAL", "9999", "XYZ"));

        assertThat(resolved).containsOnly(
                Map.entry("4046", new ResolvedPlayerId(PLAYER_A, null)),
                Map.entry("6794", new ResolvedPlayerId(PLAYER_B, null)),
                Map.entry("DAL", new ResolvedPlayerId(null, DEF_DAL)));

        ArgumentCaptor<SqlParameterSource> params = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(namedJdbc).query(eq("/thirdparty/resolveSleeperIds.sql"), params.capture(), any(RowMapper.class));
        assertThat((List<Long>) params.getValue().getValue("ids")).containsExactlyInAnyOrder(4046L, 6794L, 9999L);
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolvePlayers_espn_usesEspnIdColumn() {
        stubLinks("/thirdparty/resolveEspnIds.sql", List.of(Map.entry(4430807L, PLAYER_A)));
        stubDefenses();

        Map<String, ResolvedPlayerId> resolved = repo.resolvePlayers("espn", List.of("4430807"));

        assertThat(resolved).containsOnly(Map.entry("4430807", new ResolvedPlayerId(PLAYER_A, null)));
        verify(namedJdbc, never()).query(eq("/thirdparty/resolveSleeperIds.sql"), any(SqlParameterSource.class), any(RowMapper.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void resolvePlayers_noNumericIds_skipsTheLinkQuery() {
        stubDefenses();

        assertThat(repo.resolvePlayers("sleeper", List.of("DAL"))).containsOnlyKeys("DAL");
        verify(namedJdbc, never()).query(anyString(), any(SqlParameterSource.class), any(RowMapper.class));
    }

    // --- importLeague ---

    private static ImportedLeagueDto league() {
        return new ImportedLeagueDto(1319076337654202368L, "Doja cat so sexy", 2026, 24, 10, 3,
                1319076337662570496L, new RosterConfig(1, 2, 2, 1, 2, 0, 1, 1, 24, 14), List.of(
                new ImportedTeamDto(3, "996141837163364352", "RB University", "zang173", 4, 2,
                        new BigDecimal("411"), List.of(
                        new ImportedRosterPlayerDto("4046", true),
                        new ImportedRosterPlayerDto("DAL", false),
                        new ImportedRosterPlayerDto("9999", false))),   // not in nfl_player_id_link
                new ImportedTeamDto(7, "someone-else", "Other Team", "other", 2, 4,
                        new BigDecimal("380.5"), List.of())));
    }

    private static final Map<String, ResolvedPlayerId> RESOLVED = Map.of(
            "4046", new ResolvedPlayerId(PLAYER_A, null),
            "DAL", new ResolvedPlayerId(null, DEF_DAL));

    private void stubLeagueAndTeams() {
        when(namedJdbc.queryForObject(eq(FIND_LEAGUE_ID), any(SqlParameterSource.class), eq(Long.class))).thenReturn(42L);
        when(namedJdbc.queryForObject(eq(UPSERT_TEAM), any(SqlParameterSource.class), eq(UUID.class)))
                .thenAnswer(inv -> ((SqlParameterSource) inv.getArgument(1)).getValue("providerTeamId").equals(3) ? ROSTER_1 : ROSTER_2);
    }

    @Test
    void importLeague_runsStatementsTopDown_andReturnsLeagueId() {
        stubLeagueAndTeams();

        long leagueId = repo.importLeague(USER_ID, "sleeper", "996141837163364352", league(), RESOLVED);

        assertThat(leagueId).isEqualTo(42L);
        InOrder order = inOrder(namedJdbc);
        order.verify(namedJdbc).update(eq(INSERT_LEAGUE), any(SqlParameterSource.class));
        order.verify(namedJdbc).queryForObject(eq(FIND_LEAGUE_ID), any(SqlParameterSource.class), eq(Long.class));
        order.verify(namedJdbc).update(eq(UNLINK_USER), any(SqlParameterSource.class));
        order.verify(namedJdbc, org.mockito.Mockito.times(2)).queryForObject(eq(UPSERT_TEAM), any(SqlParameterSource.class), eq(UUID.class));
        order.verify(namedJdbc).batchUpdate(eq(CLEAR_ROSTER), any(SqlParameterSource[].class));
        order.verify(namedJdbc).batchUpdate(eq(INSERT_ROSTER), any(SqlParameterSource[].class));
    }

    @Test
    void importLeague_insertsLeagueAsPrivateInviteOnlyWithRulesJson() {
        stubLeagueAndTeams();

        repo.importLeague(USER_ID, "sleeper", "996141837163364352", league(), RESOLVED);

        ArgumentCaptor<SqlParameterSource> params = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(namedJdbc).update(eq(INSERT_LEAGUE), params.capture());
        SqlParameterSource p = params.getValue();
        assertThat(p.getValue("externalId")).isEqualTo(1319076337654202368L);
        assertThat(p.getValue("provider")).isEqualTo("sleeper");
        assertThat(p.getValue("season")).isEqualTo(2026);
        assertThat(p.getValue("leagueName")).isEqualTo("Doja cat so sexy");
        assertThat(p.getValue("visibility")).isEqualTo("PRIVATE");
        assertThat(p.getValue("joinPolicy")).isEqualTo("COMMISSIONER_INVITE");
        assertThat(p.getValue("rosterSize")).isEqualTo(24);
        assertThat(p.getValue("numTeams")).isEqualTo(10);
        assertThat(p.getValue("currentWeek")).isEqualTo(3);
        assertThat(p.getValue("leagueRules")).isEqualTo("{\"schemaVersion\":1,\"roster\":{\"qb\":1,\"rb\":2,\"wr\":2,"
                + "\"te\":1,\"flex\":2,\"superflex\":0,\"k\":1,\"def\":1,\"maxRosterSize\":24,\"benchSize\":14}}");
        assertThat(p.getValue("draftId")).isEqualTo(1319076337662570496L);
    }

    @Test
    void leagueRulesJson_isEmptyObjectWithoutASlotLayout() {
        assertThat(repo.leagueRulesJson(null)).isEqualTo("{}");
    }

    @Test
    void importLeague_linksOnlyTheImportingUsersTeam() {
        stubLeagueAndTeams();

        repo.importLeague(USER_ID, "sleeper", "996141837163364352", league(), RESOLVED);

        ArgumentCaptor<SqlParameterSource> unlink = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(namedJdbc).update(eq(UNLINK_USER), unlink.capture());
        assertThat(unlink.getValue().getValue("leagueId")).isEqualTo(42L);
        assertThat(unlink.getValue().getValue("userId")).isEqualTo(USER_ID);

        ArgumentCaptor<SqlParameterSource> teams = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(namedJdbc, org.mockito.Mockito.times(2)).queryForObject(eq(UPSERT_TEAM), teams.capture(), eq(UUID.class));
        SqlParameterSource mine = teams.getAllValues().get(0);
        SqlParameterSource theirs = teams.getAllValues().get(1);
        assertThat(mine.getValue("userId")).isEqualTo(USER_ID);
        assertThat(mine.getValue("leagueId")).isEqualTo(42L);
        assertThat(mine.getValue("teamName")).isEqualTo("RB University");
        assertThat(mine.getValue("ownerName")).isEqualTo("zang173");
        assertThat(mine.getValue("wins")).isEqualTo(4);
        assertThat(mine.getValue("totPoints")).isEqualTo(new BigDecimal("411"));
        assertThat(theirs.getValue("userId")).isNull();
    }

    @Test
    void importLeague_clearsEveryTeamsRoster_andInsertsOnlyResolvedPlayers() {
        stubLeagueAndTeams();

        repo.importLeague(USER_ID, "sleeper", "996141837163364352", league(), RESOLVED);

        ArgumentCaptor<SqlParameterSource[]> clears = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq(CLEAR_ROSTER), clears.capture());
        // the second team has no players, but its old roster still has to go
        assertThat(Arrays.stream(clears.getValue()).map(p -> p.getValue("rosterId")))
                .containsExactlyInAnyOrder(ROSTER_1, ROSTER_2);

        ArgumentCaptor<SqlParameterSource[]> inserts = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq(INSERT_ROSTER), inserts.capture());
        SqlParameterSource[] rows = inserts.getValue();
        assertThat(rows).hasSize(2);
        assertThat(rows[0].getValue("rosterId")).isEqualTo(ROSTER_1);
        assertThat(rows[0].getValue("playerId")).isEqualTo(PLAYER_A);
        assertThat(rows[0].getValue("defId")).isNull();
        assertThat(rows[0].getValue("isStarter")).isEqualTo(true);
        assertThat(rows[1].getValue("playerId")).isNull();
        assertThat(rows[1].getValue("defId")).isEqualTo(DEF_DAL);
        assertThat(rows[1].getValue("isStarter")).isEqualTo(false);
    }
}
