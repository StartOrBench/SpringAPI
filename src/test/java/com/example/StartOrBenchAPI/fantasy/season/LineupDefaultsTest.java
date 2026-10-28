package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.fantasy.season.LineupDefaults.Candidate;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

class LineupDefaultsTest {

    // 1 QB, 2 RB, 2 WR, 1 TE, 1 FLEX, no superflex, 1 K, 1 DEF
    private static final RosterConfig STANDARD = new RosterConfig(1, 2, 2, 1, 1, 0, 1, 1, 15, 6);

    private static List<Candidate> roster(String... positions) {
        List<Candidate> out = new ArrayList<>();
        for (int i = 0; i < positions.length; i++) {
            out.add(new Candidate(i + 1, positions[i]));
        }
        return out;
    }

    private static Map<String, Long> countsByPosition(List<Candidate> roster, Set<Integer> chosen) {
        return roster.stream().filter(c -> chosen.contains(c.entryId()))
                .collect(Collectors.groupingBy(Candidate::position, Collectors.counting()));
    }

    @Test
    void fillsEachSlotWithTheEarliestPickAtThatPosition() {
        List<Candidate> roster = roster("RB", "WR", "QB", "QB", "RB", "WR", "TE", "K", "DEF", "RB", "WR", "TE");

        Set<Integer> chosen = LineupDefaults.chooseStarters(STANDARD, roster);

        // QB 3 (not the second QB 4), RB 1 and 5, WR 2 and 6, TE 7, K 8, DEF 9, FLEX = earliest left-over RB/WR/TE = 10
        assertThat(chosen).containsExactlyInAnyOrder(1, 2, 3, 5, 6, 7, 8, 9, 10);
    }

    @Test
    void neverStartsMoreThanTheSlotsAllow() {
        List<Candidate> roster = roster("QB", "QB", "QB", "RB", "RB", "RB", "RB", "WR", "WR", "WR", "TE", "TE", "K", "K", "DEF", "DEF");

        Map<String, Long> counts = countsByPosition(roster, LineupDefaults.chooseStarters(STANDARD, roster));

        assertThat(counts.get("QB")).isEqualTo(1);
        assertThat(counts.get("K")).isEqualTo(1);
        assertThat(counts.get("DEF")).isEqualTo(1);
        // RB + WR + TE = 2 + 2 + 1 own slots + 1 flex
        assertThat(counts.get("RB") + counts.get("WR") + counts.get("TE")).isEqualTo(6);
    }

    @Test
    void aThinRosterJustStartsWhoItHas() {
        List<Candidate> roster = roster("QB", "RB");

        assertThat(LineupDefaults.chooseStarters(STANDARD, roster)).containsExactlyInAnyOrder(1, 2);
    }

    @Test
    void superflexTakesALeftoverQuarterbackButKickersNeverFlex() {
        RosterConfig superflex = new RosterConfig(1, 2, 2, 1, 1, 1, 1, 1, 15, 6);
        List<Candidate> roster = roster("QB", "QB", "K", "K");

        Set<Integer> chosen = LineupDefaults.chooseStarters(superflex, roster);

        assertThat(chosen).containsExactlyInAnyOrder(1, 2, 3);
    }
}
