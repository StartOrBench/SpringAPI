package com.example.StartOrBenchAPI.it;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.injuries.InjuryRepository;
import com.example.StartOrBenchAPI.injuries.dto.InjuryDto;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** V32 and POST /injuries/batch's SQL (sql/upserts/nfl_player_injuries.sql) against a real Postgres. */
class InjuryUpsertIT extends PostgresIT {

    private static InjuryRepository repo;
    private static UUID player;

    @BeforeAll
    static void migrateAll() {
        openSchema();
        migrate("latest");
        repo = new InjuryRepository(new NamedParameterJdbcTemplate(dataSource), new SqlLoader());
        player = jdbc.queryForObject(
                "insert into nfl_player_id_link (gsis_id) values ('00-injured') returning player_id", UUID.class);
    }

    @AfterAll
    static void cleanUp() {
        dropSchema();
    }

    private static Map<String, Object> injury(long injuryId) {
        return jdbc.queryForMap("select * from nfl_player_injuries where injury_id = ?", injuryId);
    }

    @Test
    void newInjury_insertsEveryColumn() {
        assertThat(repo.upsertInjuries(List.of(
                new InjuryDto(1L, player, "Questionable", "Limited", "Limited with an ankle.", "espn")))).isEqualTo(1);

        Map<String, Object> row = injury(1L);
        assertThat(row.get("player_id")).isEqualTo(player);
        assertThat(row.get("status")).isEqualTo("Questionable");
        assertThat(row.get("short_news")).isEqualTo("Limited");
        assertThat(row.get("long_news")).isEqualTo("Limited with an ankle.");
        assertThat(row.get("source")).isEqualTo("espn");
        assertThat(row.get("updated_at")).isNotNull();
    }

    @Test
    void sameInjuryId_updatesTheRowInPlace() {
        repo.upsertInjuries(List.of(new InjuryDto(2L, player, "Questionable", "a", "b", "espn")));
        Object firstUpdate = injury(2L).get("updated_at");

        assertThat(repo.upsertInjuries(List.of(new InjuryDto(2L, player, "Out", "c", null, "espn")))).isEqualTo(1);

        Map<String, Object> row = injury(2L);
        assertThat(row.get("status")).isEqualTo("Out");
        assertThat(row.get("short_news")).isEqualTo("c");
        assertThat(row.get("long_news")).isNull();
        assertThat((java.sql.Timestamp) row.get("updated_at")).isAfterOrEqualTo((java.sql.Timestamp) firstUpdate);
        assertThat(jdbc.queryForObject("select count(*) from nfl_player_injuries where injury_id = 2", Integer.class))
                .isEqualTo(1);
    }

    @Test
    void unchangedRerun_writesNothingAndKeepsUpdatedAt() {
        List<InjuryDto> rows = List.of(new InjuryDto(5L, player, "Doubtful", "s", "l", "espn"));
        repo.upsertInjuries(rows);
        Object firstUpdate = injury(5L).get("updated_at");

        assertThat(repo.upsertInjuries(rows)).isZero();
        assertThat(injury(5L).get("updated_at")).isEqualTo(firstUpdate);
    }

    @Test
    void oneBadRow_rollsBackTheWholeBatchThroughTheService() {
        var tx = new org.springframework.transaction.support.TransactionTemplate(
                new org.springframework.jdbc.datasource.DataSourceTransactionManager(dataSource));

        assertThatThrownBy(() -> tx.executeWithoutResult(s -> repo.upsertInjuries(List.of(
                new InjuryDto(6L, player, "Out", null, null, null),
                new InjuryDto(7L, UUID.randomUUID(), "Out", null, null, null)))))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(jdbc.queryForObject("select count(*) from nfl_player_injuries where injury_id = 6", Integer.class))
                .isZero();
    }

    @Test
    void nullOptionalFields_bindAsNull() {
        repo.upsertInjuries(List.of(new InjuryDto(3L, player, "Out", null, null, null)));

        Map<String, Object> row = injury(3L);
        assertThat(row.get("short_news")).isNull();
        assertThat(row.get("long_news")).isNull();
        assertThat(row.get("source")).isNull();
    }

    @Test
    void unknownPlayer_failsWithAnIntegrityViolation() {
        assertThatThrownBy(() -> repo.upsertInjuries(List.of(new InjuryDto(4L, UUID.randomUUID(), "Out", null, null, null))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}
