package com.example.StartOrBenchAPI.fantasy.lock;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The lock matches {@code nfl_player_info.team_key} (and {@code nfl_defenses.team_abbr}) to
 * {@code nfl_scoreboard.home_team / away_team} with a plain equality, which is only right while both sides use the
 * same codes. Today the one translation is ESPN's WSH, stored as WAS (V23); the pipeline and seeder do the same
 * (TEAM_CODES). If a migration starts rewriting scoreboard team codes any other way, this fails so the lock mapping
 * is looked at before it silently stops locking a team.
 */
class TeamCodeMappingTest {

    private static final Path MIGRATIONS = Path.of("src/main/resources/db/migration");
    private static final Path SQL = Path.of("src/main/resources/sql/fantasy/lock");

    @Test
    void theOnlyScoreboardCodeTranslationIsWshToWas() throws IOException {
        Pattern rewrite = Pattern.compile("update\\s+nfl_scoreboard\\s+set\\s+(home_team|away_team)\\s*=\\s*'(\\w+)'\\s+where\\s+\\1\\s*=\\s*'(\\w+)'",
                Pattern.CASE_INSENSITIVE);
        List<String> found;
        try (Stream<Path> files = Files.list(MIGRATIONS)) {
            found = files.filter(p -> p.toString().endsWith(".sql")).sorted().flatMap(p -> {
                try {
                    Matcher m = rewrite.matcher(Files.readString(p));
                    return m.results().map(r -> r.group(3) + "->" + r.group(2));
                } catch (IOException e) {
                    throw new IllegalStateException(e);
                }
            }).distinct().toList();
        }
        assertThat(found).containsExactly("WSH->WAS");
    }

    @Test
    void theLockQueriesJoinTeamsByPlainEqualityWithNoTranslation() throws IOException {
        String states = Files.readString(SQL.resolve("teamStates.sql")).toLowerCase();
        String assets = Files.readString(SQL.resolve("assetTeams.sql")).toLowerCase();

        assertThat(states).contains("t.team_key in (g.home_team, g.away_team)");
        assertThat(assets).contains("p.team_key").contains("d.team_abbr");
        assertThat(states + assets).doesNotContain("replace(").doesNotContain("case when").doesNotContain("'wsh'").doesNotContain("'la'");
    }
}
