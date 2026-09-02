package com.example.StartOrBenchAPI.fantasy.ruleset;

public record ScoringConfig (
       double passingYardsPerPoint,
       double receptionPoints // 0 standard, 0.5 half, 1.0 full FULL_PPR

){}
