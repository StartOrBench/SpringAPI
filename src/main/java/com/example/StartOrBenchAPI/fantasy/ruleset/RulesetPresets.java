package com.example.StartOrBenchAPI.fantasy.ruleset;

import com.example.StartOrBenchAPI.fantasy.ruleset.enums.RosterPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.RulesetPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.ScoringPreset;

import static com.example.StartOrBenchAPI.fantasy.ruleset.enums.RulesetPreset.SUPERFLEX;

public final class RulesetPresets {

    private void RulesetPreset(){}

    public static RulesetV1 build(RosterPreset rosterPreset, ScoringPreset scoringPreset){
        return new RulesetV1(1, setScoring(scoringPreset), setRoster(rosterPreset));
    }

    private static RosterConfig setRoster(RosterPreset rosterPreset){
        return switch (rosterPreset) {
            case SUPERFLEX -> new RosterConfig(1, 2, 2, 1, 1, 1, 1, 1, 15);
            default -> new RosterConfig(1, 2, 2, 1, 1, 0, 1, 1, 15);
        };

    }

    private static ScoringConfig setScoring(ScoringPreset scoringPreset){

        return switch (scoringPreset) {
            case HALF_PPR -> new ScoringConfig(1, 0.5);
            case PPR -> new ScoringConfig(1, 1);
            default -> new ScoringConfig(1, 0);
        };
    }

}
