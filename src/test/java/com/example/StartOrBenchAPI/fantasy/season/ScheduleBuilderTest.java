package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.fantasy.season.ScheduleBuilder.Pairing;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ScheduleBuilderTest {

    private static List<UUID> teams(int n) {
        return IntStream.rangeClosed(1, n).mapToObj(i -> new UUID(0, i)).toList();
    }

    private static Set<UUID> pair(Pairing p) {
        return Set.of(p.home(), p.away());
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 4, 6, 10, 12})
    void everyWeekHasHalfTheTeamsAsGamesAndNobodyPlaysTwice(int n) {
        List<List<Pairing>> season = ScheduleBuilder.roundRobin(teams(n), n - 1);

        assertThat(season).hasSize(n - 1);
        for (List<Pairing> week : season) {
            assertThat(week).hasSize(n / 2);
            Set<UUID> seen = new HashSet<>();
            for (Pairing g : week) {
                assertThat(g.home()).isNotEqualTo(g.away());
                assertThat(seen.add(g.home())).isTrue();
                assertThat(seen.add(g.away())).isTrue();
            }
            assertThat(seen).hasSize(n);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 4, 6, 10, 12})
    void aFullCycleHasEveryPairMeetExactlyOnce(int n) {
        List<List<Pairing>> season = ScheduleBuilder.roundRobin(teams(n), n - 1);

        List<Set<UUID>> pairs = season.stream().flatMap(List::stream).map(ScheduleBuilderTest::pair).toList();
        assertThat(pairs).hasSize(n * (n - 1) / 2);
        assertThat(new HashSet<>(pairs)).hasSize(n * (n - 1) / 2);
    }

    @Test
    void aShortSeasonIsAValidPartialCycle() {
        List<List<Pairing>> season = ScheduleBuilder.roundRobin(teams(10), 4);

        assertThat(season).hasSize(4);
        List<Set<UUID>> pairs = season.stream().flatMap(List::stream).map(ScheduleBuilderTest::pair).toList();
        assertThat(new HashSet<>(pairs)).hasSameSizeAs(pairs);
    }

    @Test
    void aLongSeasonRepeatsTheCycleWithSidesSwapped() {
        List<List<Pairing>> season = ScheduleBuilder.roundRobin(teams(4), 6);

        assertThat(season).hasSize(6);
        for (int week = 0; week < 3; week++) {
            List<Pairing> first = season.get(week);
            List<Pairing> second = season.get(week + 3);
            for (int i = 0; i < first.size(); i++) {
                assertThat(second.get(i).home()).isEqualTo(first.get(i).away());
                assertThat(second.get(i).away()).isEqualTo(first.get(i).home());
            }
        }
    }

    @Test
    void sameInputGivesTheSameSchedule() {
        assertThat(ScheduleBuilder.roundRobin(teams(8), 7)).isEqualTo(ScheduleBuilder.roundRobin(teams(8), 7));
    }

    @Test
    void rejectsOddTooSmallAndZeroWeeks() {
        assertThatThrownBy(() -> ScheduleBuilder.roundRobin(teams(5), 4)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ScheduleBuilder.roundRobin(teams(0), 4)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> ScheduleBuilder.roundRobin(teams(4), 0)).isInstanceOf(IllegalArgumentException.class);
    }
}
