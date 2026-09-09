package com.example.StartOrBenchAPI.fantasy.ruleset;

public record RulesetV1 (
        int schemaVersion,
        ScoringConfig scoring,
        RosterConfig roster
        // WaiverConfig waivers
        // tradeConfig trades

        // PlayoffConfig playoffs
){}
