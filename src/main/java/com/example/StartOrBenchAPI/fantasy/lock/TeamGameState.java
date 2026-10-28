package com.example.StartOrBenchAPI.fantasy.lock;

/** What the scoreboard says about one NFL team in one week, at one instant (see sql/fantasy/lock/teamStates.sql). */
public record TeamGameState(boolean hasGame, boolean started, boolean weekStarted, Integer byeWeek) {}
