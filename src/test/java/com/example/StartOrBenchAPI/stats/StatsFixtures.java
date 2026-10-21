package com.example.StartOrBenchAPI.stats;

import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.HashMap;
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

    /** A weekly row with only its keys set, plus any extra component values. */
    public static NflPlayerWeeklyStatsDto weekly(UUID playerId, int season, int week, Map<String, Object> stats) {
        Map<String, Object> values = new HashMap<>(stats);
        values.putAll(Map.of("playerId", playerId, "season", season, "week", week));
        return record(NflPlayerWeeklyStatsDto.class, values);
    }

    public static NflPlayerWeeklyStatsDto weekly(UUID playerId, int season, int week) {
        return weekly(playerId, season, week, Map.of());
    }

    /** A season row with only its keys set, plus any extra component values. */
    public static NflPlayerSeasonStatsDto season(UUID playerId, int season, Map<String, Object> stats) {
        Map<String, Object> values = new HashMap<>(stats);
        values.putAll(Map.of("playerId", playerId, "season", season));
        return record(NflPlayerSeasonStatsDto.class, values);
    }
}
