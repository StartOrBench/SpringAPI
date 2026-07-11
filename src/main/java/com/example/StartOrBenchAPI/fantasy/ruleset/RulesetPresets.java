package com.example.StartOrBenchAPI.fantasy.ruleset;

import com.example.StartOrBenchAPI.fantasy.ruleset.enums.RulesetPreset;

public final class RulesetPresets {
    private void RulesetPreset(){}

    private static RulesetV1 defaultFor(RulesetPreset preset){
        return switch(preset){
            case STANDARD -> standard();
            case PPR -> ppr();
            case HALF_PPR -> halfPpr();
            case SUPERFLEX -> superFlex();
        };
    }

    private static RulesetV1 standard(){
        return new RulesetV1(
                1,
                new ScoringConfig(0, 1),
                new RosterConfig(1,2,2,1,1,0,1,1,15)
        );
    }

    private static RulesetV1 ppr(){
        return new RulesetV1(
                1,
                new ScoringConfig(0, 1),
                new RosterConfig(1,2,2,1,1,0,1,1,15)
        );
    }

    private static RulesetV1 halfPpr(){
        return new RulesetV1(
                1,
                new ScoringConfig(0, 1),
                new RosterConfig(1,2,2,1,1,0,1,1,15)
        );
    }

    private static RulesetV1 superFlex(){
        return new RulesetV1(
                1,
                new ScoringConfig(0, 1),
                new RosterConfig(1,2,2,1,1,1,1,1,15)
        );
    }


}
