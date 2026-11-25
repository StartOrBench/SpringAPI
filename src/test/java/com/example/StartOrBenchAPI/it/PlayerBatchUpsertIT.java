package com.example.StartOrBenchAPI.it;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflplayers.NflPlayerRepository;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerDto;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.sql.Date;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** V30, V31 and POST /players/batch's SQL against a real Postgres. */
class PlayerBatchUpsertIT extends PostgresIT {

    private static NflPlayerRepository repo;
    private static UUID dupRicher;
    private static UUID dupPoorer;
    private static UUID dupWithInfo;
    private static UUID dupNoInfo;

    @BeforeAll
    static void migrateAroundV30() {
        openSchema();
        migrate("29");

        for (String key : List.of("KC", "BUF")) {
            jdbc.update("""
                    insert into nfl_team_info (team_key, city, nickname, full_name, conference, division, bye_week,
                                               off_scheme, def_scheme, color1, color2, logo_url, wordmark_url)
                    values (?, 'c', 'n', ?, 'X', 'Y', 99, 'o', 'd', '#000', '#fff', 'l', 'w')""", key, key);
        }
        dupPoorer = link("00-dup-a", null);
        dupRicher = link("00-dup-a", 111L);
        dupNoInfo = link("00-dup-b", 222L);
        dupWithInfo = link("00-dup-b", null);
        jdbc.update("insert into nfl_player_info (player_id, full_name) values (?, 'Has Info')", dupWithInfo);
        for (var player : Map.of("00-pup", "Physically Unable to Perform", "00-exe", "Commissioner Exempt List",
                "00-ir", "Injured Reserve").entrySet()) {
            jdbc.update("insert into nfl_player_info (player_id, status) values (?, ?)",
                    link(player.getKey(), null), player.getValue());
        }

        migrate("latest");
        repo = new NflPlayerRepository(jdbc, new SqlLoader(), new NamedParameterJdbcTemplate(dataSource));
    }

    @AfterAll
    static void cleanUp() {
        dropSchema();
    }

    private static UUID link(String gsisId, Long sleeperId) {
        return jdbc.queryForObject("insert into nfl_player_id_link (gsis_id, sleeper_id) values (?, ?) returning player_id",
                UUID.class, gsisId, sleeperId);
    }

    private static String gsisOf(UUID playerId) {
        return jdbc.queryForObject("select gsis_id from nfl_player_id_link where player_id = ?", String.class, playerId);
    }

    private static NflPlayerDto row(String gsisId, String team, String status, boolean active, Long sleeperId) {
        return new NflPlayerDto(null, team, 15, "Pat", "Mahomes", "Pat Mahomes", "QB", "OFF", active, status, "6'2\"", 225,
                LocalDate.of(1995, 9, 17), 9, "https://example.com/m.png", null, gsisId, sleeperId, 3139477L, 18890L,
                "Texas Tech", 2017, 1, 10, "KC");
    }

    private static NflPlayerDto allNull(String gsisId) {
        return new NflPlayerDto(null, null, null, null, null, null, null, null, null, null, null, null,
                null, null, null, null, gsisId, null, null, null, null, null, null, null, null);
    }

    private static Map<String, Object> info(String gsisId) {
        return jdbc.queryForMap("""
                select i.* from nfl_player_info i join nfl_player_id_link l using (player_id) where l.gsis_id = ?""", gsisId);
    }

    private static Map<String, Object> linkRow(String gsisId) {
        return jdbc.queryForMap("select * from nfl_player_id_link where gsis_id = ?", gsisId);
    }

    // ---- V30 ----

    @Test
    void v30_keepsTheDuplicateWithMoreIds() {
        assertThat(gsisOf(dupRicher)).isEqualTo("00-dup-a");
        assertThat(gsisOf(dupPoorer)).isNull();
    }

    @Test
    void v30_keepsTheDuplicateWithAnInfoRowOverOneWithMoreIds() {
        assertThat(gsisOf(dupWithInfo)).isEqualTo("00-dup-b");
        assertThat(gsisOf(dupNoInfo)).isNull();
    }

    @Test
    void v30_rejectsANewDuplicateGsisButAllowsManyNulls() {
        assertThatThrownBy(() -> link("00-dup-a", null)).isInstanceOf(DuplicateKeyException.class);
        link(null, null);
        link(null, null);
    }

    // ---- V31 ----

    @Test
    void v31_shortensPupAndExeAndLeavesOtherStatuses() {
        assertThat(info("00-pup").get("status")).isEqualTo("PUP");
        assertThat(info("00-exe").get("status")).isEqualTo("EXE");
        assertThat(info("00-ir").get("status")).isEqualTo("Injured Reserve");
    }

    // ---- upsert ----

    @Test
    void newPlayer_getsALinkRowAndAFullInfoRow() {
        assertThat(repo.upsertBatch(List.of(row("00-new", "KC", "Active", true, 4046L)))).isEqualTo(1);

        Map<String, Object> link = linkRow("00-new");
        assertThat(link.get("sleeper_id")).isEqualTo(4046L);
        assertThat(link.get("espn_id")).isEqualTo(3139477L);
        assertThat(link.get("fantasy_data_id")).isEqualTo(18890L);

        Map<String, Object> info = info("00-new");
        assertThat(info.get("player_id")).isEqualTo(link.get("player_id"));
        assertThat(info.get("team_key")).isEqualTo("KC");
        assertThat(info.get("number")).isEqualTo(15);
        assertThat(info.get("full_name")).isEqualTo("Pat Mahomes");
        assertThat(info.get("pos_category")).isEqualTo("OFF");
        assertThat(info.get("active")).isEqualTo(true);
        assertThat(info.get("height")).isEqualTo("6'2\"");
        assertThat(info.get("birthdate")).isEqualTo(Date.valueOf("1995-09-17"));
        assertThat(info.get("headshot_url")).isEqualTo("https://example.com/m.png");
        assertThat(info.get("college")).isEqualTo("Texas Tech");
        assertThat(info.get("draft_pick")).isEqualTo(10);
    }

    @Test
    void existingPlayer_onlyChangesTeamStatusAndActive() {
        repo.upsertBatch(List.of(row("00-existing", "KC", "Active", true, null)));
        NflPlayerDto changed = new NflPlayerDto(null, "BUF", 99, "New", "Name", "New Name", "WR", "DEF", false, "Inactive",
                "5'0\"", 100, LocalDate.of(2000, 1, 1), 0, "other", null, "00-existing", null, null, null, "Other", 2000, 7, 200, "BUF");

        assertThat(repo.upsertBatch(List.of(changed))).isEqualTo(1);

        Map<String, Object> info = info("00-existing");
        assertThat(info.get("team_key")).isEqualTo("BUF");
        assertThat(info.get("status")).isEqualTo("Inactive");
        assertThat(info.get("active")).isEqualTo(false);
        assertThat(info.get("full_name")).isEqualTo("Pat Mahomes");
        assertThat(info.get("position")).isEqualTo("QB");
        assertThat(info.get("number")).isEqualTo(15);
        assertThat(info.get("college")).isEqualTo("Texas Tech");
        assertThat(info.get("draft_pick")).isEqualTo(10);
    }

    @Test
    void unchangedPlayer_writesNothing() {
        List<NflPlayerDto> rows = List.of(row("00-same", "KC", "Active", true, 7L));
        repo.upsertBatch(rows);
        Object linkUpdated = linkRow("00-same").get("updated_at");
        Object infoUpdated = info("00-same").get("updated_at");

        assertThat(repo.upsertBatch(rows)).isZero();

        assertThat(linkRow("00-same").get("updated_at")).isEqualTo(linkUpdated);
        assertThat(info("00-same").get("updated_at")).isEqualTo(infoUpdated);
    }

    @Test
    void linkIds_fillGapsButNeverOverwrite() {
        link("00-gaps", 1L);
        jdbc.update("update nfl_player_id_link set espn_id = null, fantasy_data_id = null where gsis_id = '00-gaps'");

        repo.upsertBatch(List.of(row("00-gaps", "KC", "Active", true, 2L)));

        Map<String, Object> link = linkRow("00-gaps");
        assertThat(link.get("sleeper_id")).isEqualTo(1L);
        assertThat(link.get("espn_id")).isEqualTo(3139477L);
        assertThat(link.get("fantasy_data_id")).isEqualTo(18890L);
    }

    @Test
    void nullFields_bindAsNull() {
        assertThat(repo.upsertBatch(List.of(allNull("00-nulls")))).isEqualTo(1);

        Map<String, Object> info = info("00-nulls");
        assertThat(info.get("team_key")).isNull();
        assertThat(info.get("birthdate")).isNull();
        assertThat(info.get("active")).isNull();
    }

    @Test
    void unknownTeam_failsTheBatch() {
        assertThatThrownBy(() -> repo.upsertBatch(List.of(row("00-badteam", "XYZ", "Active", true, null))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
