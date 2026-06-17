package com.example.StartOrBenchAPI.fantasy.leagues.ruleset;

public class RulesetConfig {

    // EXAMPLES ONLY

    double passingYardsPerPoint;   // e.g. 0.04 (1pt per 25yds)
    double passingTdPoints;        // e.g. 4.0
    double rushingYardsPerPoint;   // e.g. 0.1
    double receptionPoints;        // 0 = standard, 0.5 = half, 1.0 = PPR
    double rushingTdPoints;
    double receivingTdPoints;

    // Roster slots
    int qbSlots;
    int rbSlots;
    int wrSlots;
    int teSlots;
    int flexSlots;
    int benchSlots;
    boolean superflex;

}
