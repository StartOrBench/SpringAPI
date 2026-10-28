package com.example.StartOrBenchAPI.fantasy.lock;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class LockRulesTest {

    private static final int WEEK = 7;

    // hasGame, started, weekStarted, byeWeek
    private static TeamGameState state(boolean hasGame, boolean started, boolean weekStarted, Integer bye) {
        return new TeamGameState(hasGame, started, weekStarted, bye);
    }

    @Test
    void aGameThatHasNotStartedLeavesThePlayerFree() {
        assertThat(LockRules.isLocked(state(true, false, false, 11), WEEK)).isFalse();
        // other games of the week have been played, this team's has not: still free
        assertThat(LockRules.isLocked(state(true, false, true, 11), WEEK)).isFalse();
    }

    @Test
    void aStartedGameLocksThePlayer_evenIfTheRowIsLaterMarkedPostponed() {
        // "started" is computed from game_state <> 'pre' or kickoff <= now, so a started-then-postponed game still reads as started
        assertThat(LockRules.isLocked(state(true, true, true, 11), WEEK)).isTrue();
    }

    @Test
    void aTeamOnItsByeIsFree_evenAfterTheWeekBegan() {
        assertThat(LockRules.isLocked(state(false, false, true, WEEK), WEEK)).isFalse();
    }

    @Test
    void aMissingGameRowFailsClosedOnceTheWeekHasBegun_andIsFreeBefore() {
        TeamGameState afterKickoff = state(false, false, true, 11);
        assertThat(LockRules.isLocked(afterKickoff, WEEK)).isTrue();
        assertThat(LockRules.lockedByMissingGame(afterKickoff, WEEK)).isTrue();

        TeamGameState beforeAnyKickoff = state(false, false, false, 11);
        assertThat(LockRules.isLocked(beforeAnyKickoff, WEEK)).isFalse();
    }

    @Test
    void aTeamWithNoByeOnRecordAndNoGameIsTreatedAsMissing() {
        assertThat(LockRules.isLocked(state(false, false, true, null), WEEK)).isTrue();
    }

    @Test
    void lockedByMissingGameIsFalseForOrdinaryLocks() {
        assertThat(LockRules.lockedByMissingGame(state(true, true, true, 11), WEEK)).isFalse();
    }
}
