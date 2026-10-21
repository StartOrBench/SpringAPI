package com.example.StartOrBenchAPI.stats;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;

import java.lang.reflect.RecordComponent;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.Map;
import java.util.UUID;

/** Builds the wide stats records by component name; anything not given is null. */
public final class StatsFixtures {
    private StatsFixtures() {}

    public static <T extends Record> T record(Class<T> type, Map<String, Object> values) {
        RecordComponent[] components = type.getRecordComponents();
        Class<?>[] types = Arrays.stream(components).map(RecordComponent::getType).toArray(Class[]::new);
        Object[] args = Arrays.stream(components).map(c -> values.get(c.getName())).toArray();
        try {
            return type.getDeclaredConstructor(types).newInstance(args);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static NflPlayerWeeklyStatsDto weekly(UUID playerId, int season, int week) {
        return record(NflPlayerWeeklyStatsDto.class, Map.of(
                "playerId", playerId, "season", season, "week", week, "seasonType", "REG",
                "team", "KC", "opponentTeam", "BUF", "passingYards", 300,
                "fantasyPoints", new BigDecimal("18.4"), "fantasyPointsPpr", new BigDecimal("24.4")));
    }
}
