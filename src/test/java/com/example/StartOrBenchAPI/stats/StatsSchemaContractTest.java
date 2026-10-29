package com.example.StartOrBenchAPI.stats;

import com.example.StartOrBenchAPI.mlservice.dto.MlRecentWeeklyStatsDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseFantasyStatsDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseLiveStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSimplifiedStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.NflTeamSeasonStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyLiveStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflTeamWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsSimplifiedDto;
import com.fasterxml.jackson.annotation.JsonAlias;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.charset.StandardCharsets;
import java.sql.ResultSet;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/** Checks the stats DTOs and SQL against the migrations, which unit tests with mocked SQL can't see. */
class StatsSchemaContractTest {
    private static final Pattern COLUMN = Pattern.compile("^\\s+([a-z_0-9]+)\\s+(?:int|numeric|text|uuid)\\b",
            Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);

    static String read(String path) throws IOException {
        return new ClassPathResource(path).getContentAsString(StandardCharsets.UTF_8);
    }

    static List<String> tableColumns(String migration) throws IOException {
        Matcher m = COLUMN.matcher(read("db/migration/" + migration));
        List<String> columns = new ArrayList<>();
        while (m.find()) columns.add(m.group(1));
        return columns;
    }

    /** Column name to record component name: passing_2pt_conversions -> passing2ptConversions,
     *  fg_made_0_19 -> fgMade0To19, fg_made_60_ -> fgMade60Plus. */
    static String camel(String column) {
        String c = column.replaceAll("_(\\d+)_(\\d+)$", "_$1To$2").replaceAll("_(\\d+)_$", "_$1Plus");
        StringBuilder out = new StringBuilder();
        String[] parts = c.split("_");
        out.append(parts[0]);
        for (int i = 1; i < parts.length; i++) out.append(Character.toUpperCase(parts[i].charAt(0))).append(parts[i].substring(1));
        return out.toString();
    }

    static List<String> selected(String sql, String alias) {
        Matcher m = Pattern.compile("\\b" + alias + "\\.([a-z_0-9]+)").matcher(sql);
        List<String> columns = new ArrayList<>();
        while (m.find()) columns.add(m.group(1));
        return columns;
    }

    static void assertDtoMirrors(Class<? extends Record> dto, List<String> columns) throws NoSuchFieldException {
        List<String> components = Arrays.stream(dto.getRecordComponents()).map(RecordComponent::getName).toList();
        assertThat(components).containsExactlyElementsOf(columns.stream().map(StatsSchemaContractTest::camel).toList());
        for (String column : columns) {
            JsonAlias alias = dto.getDeclaredField(camel(column)).getAnnotation(JsonAlias.class);
            assertThat(alias).as(column).isNotNull();
            assertThat(alias.value()).as(column).containsExactly(column);
        }
    }

    /** A ResultSet that answers null to everything and records which columns were asked for. */
    static ResultSet recordingResultSet(List<String> asked) {
        return mock(ResultSet.class, invocation -> {
            if (invocation.getArguments().length > 0 && invocation.getArgument(0) instanceof String col) asked.add(col);
            return invocation.getMethod().getReturnType().isPrimitive() ? defaultPrimitive(invocation.getMethod().getReturnType()) : null;
        });
    }

    static Object defaultPrimitive(Class<?> type) {
        return type == boolean.class ? false : type == double.class ? 0.0 : type == float.class ? 0f : type == long.class ? 0L : 0;
    }

    @Test
    void playerWeeklyDtoMirrorsV13() throws Exception {
        assertDtoMirrors(NflPlayerWeeklyStatsDto.class, tableColumns("V13__create_nfl_player_weekly_stats.sql"));
    }

    @Test
    void playerWeeklyMapperReadsEveryColumnAndKeepsNulls() throws Exception {
        List<String> asked = new ArrayList<>();

        NflPlayerWeeklyStatsDto dto = NflPlayerWeeklyStatsDto.ROW_MAPPER.mapRow(recordingResultSet(asked), 0);

        assertThat(asked).containsExactlyElementsOf(tableColumns("V13__create_nfl_player_weekly_stats.sql"));
        assertThat(dto.completions()).isNull();
        assertThat(dto.passingEpa()).isNull();
        assertThat(dto.fgMade60Plus()).isNull();
    }

    @Test
    void fullWeeklyReadsSelectEveryColumnInOrder() throws Exception {
        List<String> columns = tableColumns("V13__create_nfl_player_weekly_stats.sql");
        for (String file : List.of("allPlayerWeeklyStats.sql", "playerWeeklyStats.sql")) {
            assertThat(selected(read("sql/stats/weekly/" + file), "w")).as(file).startsWith(columns.toArray(String[]::new));
        }
    }

    @Test
    void mlRecentWeeklyMapperReadsEveryWeeklyColumnPlusPositionAndNameAndKeepsNulls() throws Exception {
        List<String> asked = new ArrayList<>();

        MlRecentWeeklyStatsDto dto = MlRecentWeeklyStatsDto.ROW_MAPPER.mapRow(recordingResultSet(asked), 0);

        List<String> expected = new ArrayList<>(tableColumns("V13__create_nfl_player_weekly_stats.sql"));
        expected.addAll(List.of("position", "full_name"));
        assertThat(asked).containsExactlyElementsOf(expected);
        assertThat(dto.stats().completions()).isNull();
        assertThat(dto.position()).isNull();
        assertThat(dto.fullName()).isNull();
    }

    @Test
    void mlRecentWeeklyReadSelectsEveryWeeklyColumnInOrderThenPlayerInfoColumnsThatExistInV9() throws Exception {
        String sql = read("sql/mlservice/recentPlayerWeeklyStats.sql");
        List<String> columns = tableColumns("V13__create_nfl_player_weekly_stats.sql");

        assertThat(selected(sql, "w")).startsWith(columns.toArray(String[]::new));
        assertThat(aliasesOf(sql, "nfl_player_weekly_stats")).containsExactly("w");
        assertThat(columns).containsAll(selected(sql, "w"));
        assertThat(tableColumns("V9__create_nfl_player_info.sql")).contains("player_id", "position", "full_name");
        assertThat(selected(sql, "p")).contains("position", "full_name").doesNotContain("birthdate", "headshot_url");
    }

    @Test
    void weeklyReadsOnlyUseRealColumns() throws Exception {
        List<String> columns = tableColumns("V13__create_nfl_player_weekly_stats.sql");
        var files = new PathMatchingResourcePatternResolver().getResources("classpath:sql/stats/weekly/*.sql");
        assertThat(files).isNotEmpty();
        for (var file : files) {
            String sql = file.getContentAsString(StandardCharsets.UTF_8);
            for (String alias : aliasesOf(sql, "nfl_player_weekly_stats")) {
                assertThat(columns).as(file.getFilename() + " " + alias).containsAll(selected(sql, alias));
            }
        }
    }

    @Test
    void playerSeasonDtoMirrorsV14() throws Exception {
        assertDtoMirrors(NflPlayerSeasonStatsDto.class, tableColumns("V14__create_nfl_player_seasonal_stats.sql"));
    }

    @Test
    void playerSeasonMapperReadsEveryColumnAndKeepsNulls() throws Exception {
        List<String> asked = new ArrayList<>();

        NflPlayerSeasonStatsDto dto = NflPlayerSeasonStatsDto.ROW_MAPPER.mapRow(recordingResultSet(asked), 0);

        assertThat(asked).containsExactlyElementsOf(tableColumns("V14__create_nfl_player_seasonal_stats.sql"));
        assertThat(dto.games()).isNull();
        assertThat(dto.fantasyPointsPpr()).isNull();
    }

    @Test
    void simplifiedSeasonMapperReadsWhatItsQueriesSelectAndKeepsNulls() throws Exception {
        List<String> asked = new ArrayList<>();

        NflPlayerSimplifiedStatsDto dto = NflPlayerSimplifiedStatsDto.ROW_MAPPER.mapRow(recordingResultSet(asked), 0);

        assertThat(tableColumns("V14__create_nfl_player_seasonal_stats.sql")).containsAll(asked);
        for (String file : List.of("playerSeasonStatsSimplified.sql", "nflTeamPlayersSeasonStatsSimplified.sql")) {
            String select = read("sql/stats/season/" + file).split("FROM")[0];
            assertThat(selected(select, "s")).as(file).containsExactlyElementsOf(asked);
        }
        assertThat(dto.season()).isNull();
        assertThat(dto.passingYards()).isNull();
    }

    @Test
    void fullSeasonReadsSelectEveryColumnInOrder() throws Exception {
        List<String> columns = tableColumns("V14__create_nfl_player_seasonal_stats.sql");
        for (String file : List.of("playerSeasonStats.sql", "nflTeamPlayersSeasonStats.sql")) {
            assertThat(selected(read("sql/stats/season/" + file), "s")).as(file).startsWith(columns.toArray(String[]::new));
        }
    }

    @Test
    void seasonReadsOnlyUseRealColumns() throws Exception {
        List<String> columns = tableColumns("V14__create_nfl_player_seasonal_stats.sql");
        var files = new PathMatchingResourcePatternResolver().getResources("classpath:sql/stats/season/*.sql");
        assertThat(files).isNotEmpty();
        for (var file : files) {
            String sql = file.getContentAsString(StandardCharsets.UTF_8);
            for (String alias : aliasesOf(sql, "nfl_player_seasonal_stats")) {
                assertThat(columns).as(file.getFilename() + " " + alias).containsAll(selected(sql, alias));
            }
        }
    }

    @Test
    void playerWeeklyUpsertMirrorsV13AndItsDto() throws Exception {
        assertUpsertMirrors("nfl_player_weekly_stats.sql", "V13__create_nfl_player_weekly_stats.sql",
                NflPlayerWeeklyStatsDto.class, List.of("player_id", "season", "week"));
    }

    @Test
    void playerSeasonUpsertMirrorsV14AndItsDto() throws Exception {
        assertUpsertMirrors("nfl_player_seasonal_stats.sql", "V14__create_nfl_player_seasonal_stats.sql",
                NflPlayerSeasonStatsDto.class, List.of("player_id", "season"));
    }

    @Test
    void teamWeeklyDtoMapperAndUpsertMirrorV10() throws Exception {
        List<String> columns = tableColumns("V10__create_nfl_team_weekly_stats.sql");
        assertDtoMirrors(NflTeamWeeklyStatsDto.class, columns);
        List<String> asked = new ArrayList<>();
        assertThat(NflTeamWeeklyStatsDto.ROW_MAPPER.mapRow(recordingResultSet(asked), 0).defSacks()).isNull();
        assertThat(asked).containsExactlyElementsOf(columns);
        assertUpsertMirrors("nfl_team_weekly_stats.sql", "V10__create_nfl_team_weekly_stats.sql",
                NflTeamWeeklyStatsDto.class, List.of("team_id", "season", "week"));
    }

    @Test
    void teamSeasonDtoMapperAndUpsertMirrorV8() throws Exception {
        List<String> columns = tableColumns("V8__create_nfl_team_seasonal_stats.sql");
        assertDtoMirrors(NflTeamSeasonStatsDto.class, columns);
        List<String> asked = new ArrayList<>();
        assertThat(NflTeamSeasonStatsDto.ROW_MAPPER.mapRow(recordingResultSet(asked), 0).games()).isNull();
        assertThat(asked).containsExactlyElementsOf(columns);
        assertUpsertMirrors("nfl_team_seasonal_stats.sql", "V8__create_nfl_team_seasonal_stats.sql",
                NflTeamSeasonStatsDto.class, List.of("team_id", "season"));
    }

    @Test
    void liveWeeklyUpsertOnlyTouchesTheLiveDtosColumns() throws Exception {
        List<String> table = tableColumns("V13__create_nfl_player_weekly_stats.sql");
        List<String> keys = List.of("player_id", "season", "week");
        List<String> live = new ArrayList<>();
        for (RecordComponent c : NflPlayerWeeklyLiveStatsDto.class.getRecordComponents()) {
            String column = NflPlayerWeeklyLiveStatsDto.class.getDeclaredField(c.getName()).getAnnotation(JsonAlias.class).value()[0];
            assertThat(camel(column)).isEqualTo(c.getName());
            live.add(column);
        }
        assertThat(table).containsAll(live);
        assertThat(live).startsWith(keys.toArray(String[]::new));
        assertThat(live).isSortedAccordingTo(java.util.Comparator.comparingInt(table::indexOf));

        String sql = read("sql/upserts/nfl_player_weekly_stats_live.sql");
        Matcher insert = Pattern.compile("insert into nfl_player_weekly_stats \\((.*?)\\)\\s*values \\((.*?)\\)\\s*on conflict \\((.*?)\\)", Pattern.DOTALL).matcher(sql);
        assertThat(insert.find()).isTrue();
        assertThat(Arrays.stream(insert.group(1).split(",")).map(String::trim).toList()).isEqualTo(live);
        assertThat(Arrays.stream(insert.group(2).split(",")).map(s -> s.trim().substring(1)).toList())
                .isEqualTo(live.stream().map(StatsSchemaContractTest::camel).toList());
        assertThat(Arrays.stream(insert.group(3).split(",")).map(String::trim).toList()).isEqualTo(keys);
        List<String> updated = new ArrayList<>();
        Matcher set = Pattern.compile("(\\w+) = excluded\\.(\\w+)").matcher(sql);
        while (set.find()) updated.add(set.group(1));
        assertThat(updated).isEqualTo(live.subList(keys.size(), live.size()));
    }

    @Test
    void defenseLiveDtoAndUpsertMirrorV24() throws Exception {
        assertDtoMirrors(NflDefenseLiveStatsDto.class, tableColumns("V24__create_nfl_defense_weekly_stats.sql"));
        assertUpsertMirrors("nfl_defense_weekly_stats.sql", "V24__create_nfl_defense_weekly_stats.sql",
                NflDefenseLiveStatsDto.class, List.of("def_id", "season", "week"));
    }

    @Test
    void defenseFantasyMapperReadsWhatItsQuerySelectsAndKeepsNulls() throws Exception {
        List<String> columns = tableColumns("V24__create_nfl_defense_weekly_stats.sql");
        List<String> asked = new ArrayList<>();

        NflDefenseFantasyStatsDto dto = NflDefenseFantasyStatsDto.ROW_MAPPER.mapRow(recordingResultSet(asked), 0);

        List<String> expected = new ArrayList<>(List.of("team_abbr"));
        expected.addAll(columns);
        assertThat(asked).containsExactlyElementsOf(expected);
        String select = read("sql/nfldefenses/fantasyStats.sql").split("FROM")[0];
        assertThat(selected(select, "d")).containsExactly("team_abbr");
        assertThat(selected(select, "f")).containsExactlyElementsOf(columns);
        assertThat(dto.pointsAllowed()).isNull();
        assertThat(dto.fantasyPointsPpr()).isNull();
    }

    @Test
    void simplifiedWeeklyQueriesOutputWhatTheirMapperReads() throws Exception {
        List<String> asked = new ArrayList<>();
        NflWeeklyStatsSimplifiedDto.ROW_MAPPER.mapRow(recordingResultSet(asked), 0);
        for (String file : List.of("topFivePerformers.sql", "simplifiedPlayerWeeklyStats.sql", "playerStatsByPosition.sql")) {
            assertThat(outputColumns(read("sql/stats/weekly/" + file))).as(file).containsExactlyElementsOf(asked);
        }
    }

    /** Output names of the final SELECT: the alias after AS, else the bare column. */
    static List<String> outputColumns(String sql) {
        String select = sql.substring(sql.lastIndexOf("\nSELECT\n") + 8, sql.indexOf("\nFROM ", sql.lastIndexOf("\nSELECT\n")));
        return Arrays.stream(select.split(",\\s*\\n")).map(String::trim).map(item -> {
            Matcher alias = Pattern.compile("(?i)\\bAS\\s+(\\w+)$").matcher(item);
            return alias.find() ? alias.group(1) : item.substring(item.lastIndexOf('.') + 1);
        }).toList();
    }

    /** Insert columns are the table's, :params are the DTO's components, and a conflict overwrites every non-key column. */
    static void assertUpsertMirrors(String file, String migration, Class<? extends Record> dto, List<String> keys) throws IOException {
        String sql = read("sql/upserts/" + file);
        List<String> columns = tableColumns(migration);
        Matcher insert = Pattern.compile("insert into \\w+ \\((.*?)\\)\\s*values \\((.*?)\\)\\s*on conflict \\((.*?)\\)", Pattern.DOTALL).matcher(sql);
        assertThat(insert.find()).as(file).isTrue();
        assertThat(Arrays.stream(insert.group(1).split(",")).map(String::trim).toList()).as(file + " columns").containsExactlyElementsOf(columns);
        List<String> params = new ArrayList<>();
        Matcher p = Pattern.compile(":(\\w+)").matcher(insert.group(2));
        while (p.find()) params.add(p.group(1));
        assertThat(params).as(file + " params").containsExactlyElementsOf(
                Arrays.stream(dto.getRecordComponents()).map(RecordComponent::getName).toList());
        assertThat(Arrays.stream(insert.group(3).split(",")).map(String::trim).toList()).as(file + " conflict").isEqualTo(keys);
        List<String> updated = new ArrayList<>();
        Matcher set = Pattern.compile("(\\w+) = excluded\\.(\\w+)").matcher(sql);
        while (set.find()) {
            assertThat(set.group(2)).isEqualTo(set.group(1));
            updated.add(set.group(1));
        }
        assertThat(updated).as(file + " update set").containsExactlyElementsOf(columns.stream().filter(c -> !keys.contains(c)).toList());
    }

    static List<String> aliasesOf(String sql, String table) {
        Matcher m = Pattern.compile(table + "\\s+(?:as\\s+)?([a-z]+)\\b", Pattern.CASE_INSENSITIVE).matcher(sql);
        List<String> aliases = new ArrayList<>();
        while (m.find()) {
            if (!List.of("where", "group", "order", "join", "left", "on").contains(m.group(1).toLowerCase())) aliases.add(m.group(1));
        }
        return aliases;
    }
}
