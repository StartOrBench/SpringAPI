package com.example.StartOrBenchAPI.fantasy.ruleset;


// Stores the number of roster slots per position superflex set to 0 if not a superflex league
public record RosterConfig (
        int qb,
        int rb,
        int wr,
        int te,
        int flex,          // RB/WR/TE eligible
        int superflex,     // QB/RB/WR/TE eligible — 0 in standard, 1 in superflex leagues
        int k,
        int def,
        int maxRosterSize,
        int benchSize
){}
