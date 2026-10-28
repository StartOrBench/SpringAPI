package com.example.StartOrBenchAPI.it;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.thirdparty.ThirdPartyImportRepository;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedTeamDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** insertLeague.sql against a real Postgres: seeding a league, and filling in a missing slot layout on re-import. */
class ThirdPartyImportIT extends PostgresIT {

    private static final RosterConfig DOJA = new RosterConfig(1, 2, 2, 1, 2, 0, 1, 1, 24, 14);
    private static final RosterConfig CHANGED = new RosterConfig(1, 1, 1, 1, 1, 1, 1, 1, 20, 12);

    private static ThirdPartyImportRepository repo;
    private static final ObjectMapper JSON = new ObjectMapper();

    @BeforeAll
    static void migrateAll() {
        openSchema();
        migrate("latest");
        repo = new ThirdPartyImportRepository(jdbc, new NamedParameterJdbcTemplate(dataSource), new SqlLoader(), JSON);
    }

    @AfterAll
    static void cleanUp() {
        dropSchema();
    }

    /** A one-team league with no players; nobody in it is the importing user, so no users row is needed. */
    private static long importLeague(long externalId, String name, RosterConfig roster) {
        ImportedLeagueDto league = new ImportedLeagueDto(externalId, name, 2026, 24, 10, 3, 7L, roster,
                List.of(new ImportedTeamDto(1, "someone-else", "Team", "owner", 0, 0, BigDecimal.ZERO, List.of())));
        return repo.importLeague(UUID.randomUUID(), "sleeper", "importer", league, Map.of());
    }

    private static RosterConfig storedRoster(long leagueId) throws Exception {
        String rules = jdbc.queryForObject("select league_rules::text from fantasy_leagues where league_id = ?",
                String.class, leagueId);
        var roster = JSON.readTree(rules).get("roster");
        return roster == null ? null : JSON.treeToValue(roster, RosterConfig.class);
    }

    @Test
    void firstImportStoresTheSlotLayout() throws Exception {
        long leagueId = importLeague(101, "First", DOJA);

        assertThat(storedRoster(leagueId)).isEqualTo(DOJA);
        assertThat(jdbc.queryForObject("select league_rules->>'schemaVersion' from fantasy_leagues where league_id = ?",
                String.class, leagueId)).isEqualTo("1");
    }

    @Test
    void reimportFillsALeagueSeededWithoutALayout_andLeavesItsOtherFieldsAlone() throws Exception {
        long leagueId = importLeague(102, "Original name", null);
        assertThat(storedRoster(leagueId)).isNull();

        long again = importLeague(102, "Renamed on the provider", DOJA);

        assertThat(again).isEqualTo(leagueId);
        assertThat(storedRoster(leagueId)).isEqualTo(DOJA);
        assertThat(jdbc.queryForObject("select league_name from fantasy_leagues where league_id = ?", String.class, leagueId))
                .isEqualTo("Original name");
    }

    @Test
    void reimportNeverReplacesAStoredLayout() throws Exception {
        long leagueId = importLeague(103, "Locked", DOJA);

        importLeague(103, "Locked", CHANGED);
        importLeague(103, "Locked", null);

        assertThat(storedRoster(leagueId)).isEqualTo(DOJA);
    }
}
