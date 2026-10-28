package com.example.StartOrBenchAPI.fantasy.settlement;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class StarterRowTest {

    private static StarterRow player(boolean hasGame, boolean hasRow, boolean finalRow, boolean teamFinal) {
        return new StarterRow(UUID.randomUUID(), UUID.randomUUID(), null, "WR", hasGame, hasRow, finalRow,
                BigDecimal.TEN, 3, 0, 0, 0, 0, 0, false, null, teamFinal);
    }

    private static StarterRow defense(boolean hasGame, boolean hasRow) {
        return new StarterRow(UUID.randomUUID(), null, UUID.randomUUID(), "DEF", hasGame, false, false,
                null, null, 0, 0, 0, 0, 0, hasRow, BigDecimal.ONE, false);
    }

    @Test
    void aByeIsAlwaysFinal() {
        assertThat(player(false, false, false, false).statsFinal()).isTrue();
        assertThat(defense(false, false).statsFinal()).isTrue();
    }

    @Test
    void aPlayerWithAFinalRowIsFinal_butALiveOnlyRowIsNot() {
        assertThat(player(true, true, true, true).statsFinal()).isTrue();
        assertThat(player(true, true, false, true).statsFinal()).isFalse();
    }

    @Test
    void aPlayerWithNoRowDidNotPlayOnlyOnceTheirTeamsFinalStatsAreLoaded() {
        assertThat(player(true, false, false, true).statsFinal()).isTrue();
        assertThat(player(true, false, false, false).statsFinal()).isFalse();
    }

    @Test
    void aDefenseNeedsItsRow() {
        assertThat(defense(true, true).statsFinal()).isTrue();
        assertThat(defense(true, false).statsFinal()).isFalse();
    }
}
