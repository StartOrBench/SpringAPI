package com.example.StartOrBenchAPI.fantasy.ruleset;

import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine.StatLine;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class ScoringEngineTest {

    private final ScoringEngine engine = new ScoringEngine();
    private static final ScoringConfig STANDARD = new ScoringConfig(0);
    private static final ScoringConfig HALF = new ScoringConfig(0.5);
    private static final ScoringConfig FULL = new ScoringConfig(1.0);

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    // a WR with 8 catches whose full-PPR total is 21.4 (so 13.4 without the catches)
    private final StatLine wr = StatLine.skill("WR", d("21.4"), 8);

    @Test
    void aLeagueThatPaysAFullPointPerCatchKeepsTheStoredTotal() {
        assertThat(engine.playerPoints(wr, FULL)).isEqualByComparingTo("21.40");
    }

    @Test
    void halfPprTakesBackHalfAPointPerCatch() {
        assertThat(engine.playerPoints(wr, HALF)).isEqualByComparingTo("17.40");
    }

    @Test
    void standardTakesBackEveryCatchPoint() {
        assertThat(engine.playerPoints(wr, STANDARD)).isEqualByComparingTo("13.40");
    }

    @Test
    void aQuarterbackWithNoCatchesIsTheSameInEveryFormat() {
        StatLine qb = StatLine.skill("QB", d("24.7"), 0);
        assertThat(engine.playerPoints(qb, STANDARD)).isEqualByComparingTo("24.70");
        assertThat(engine.playerPoints(qb, FULL)).isEqualByComparingTo("24.70");
    }

    @Test
    void aNegativeGameStaysNegative() {
        StatLine bad = StatLine.skill("RB", d("-1.6"), 2);
        assertThat(engine.playerPoints(bad, FULL)).isEqualByComparingTo("-1.60");
        assertThat(engine.playerPoints(bad, STANDARD)).isEqualByComparingTo("-3.60");
    }

    @Test
    void missingNumbersCountAsZero() {
        assertThat(engine.playerPoints(StatLine.skill("TE", null, null), HALF)).isEqualByComparingTo("0.00");
        assertThat(engine.playerPoints(null, HALF)).isEqualByComparingTo("0.00");
    }

    @Test
    void kickersAreScoredFromTheirKicks_notFromTheStoredZero() {
        // 2 short FGs (6) + one 45-yarder (4) + one 52-yarder (5) + 3 PATs (3) - 1 miss = 17
        StatLine k = new StatLine("K", d("0.0"), 0, 2, 1, 1, 1, 3);
        assertThat(engine.playerPoints(k, STANDARD)).isEqualByComparingTo("17.00");
        assertThat(engine.playerPoints(k, FULL)).isEqualByComparingTo("17.00");
    }

    @Test
    void aKickerWhoOnlyMissedScoresNegative_andOneWithNoKicksScoresZero() {
        assertThat(engine.playerPoints(new StatLine("K", d("0"), 0, 0, 0, 0, 2, 0), FULL)).isEqualByComparingTo("-2.00");
        assertThat(engine.playerPoints(new StatLine("K", d("0"), 0, null, null, null, null, null), FULL))
                .isEqualByComparingTo("0.00");
    }

    @Test
    void defenseUsesItsStoredTotalWhateverTheReceptionSetting() {
        assertThat(engine.defensePoints(d("12"))).isEqualByComparingTo("12.00");
        assertThat(engine.defensePoints(d("-3.5"))).isEqualByComparingTo("-3.50");
        assertThat(engine.defensePoints(null)).isEqualByComparingTo("0.00");
    }

    @Test
    void resultsAreRoundedToTwoPlaces() {
        assertThat(engine.playerPoints(StatLine.skill("WR", d("10.005"), 0), FULL)).isEqualByComparingTo("10.01");
    }
}
