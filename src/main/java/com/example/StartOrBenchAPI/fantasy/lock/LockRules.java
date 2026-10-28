package com.example.StartOrBenchAPI.fantasy.lock;

/**
 * The per-game lock rule, pure so it is tested on its own. A player is locked once his own team's game has begun;
 * it stays locked even if the game is later marked postponed. No game for the team that week is normal only on the
 * team's bye; otherwise the scoreboard is missing a row, and once any game of the week has begun that fails closed
 * (locked) so a stale scoreboard can't unlock players who already played.
 */
public final class LockRules {
    private LockRules() {
    }

    public static boolean isLocked(TeamGameState state, int week) {
        if (state.started()) {
            return true;
        }
        if (state.hasGame()) {
            return false;
        }
        if (state.byeWeek() != null && state.byeWeek() == week) {
            return false;
        }
        return state.weekStarted();
    }

    /** True when {@link #isLocked} is true only because the scoreboard row is missing (worth a log line). */
    public static boolean lockedByMissingGame(TeamGameState state, int week) {
        return isLocked(state, week) && !state.started() && !state.hasGame();
    }
}
