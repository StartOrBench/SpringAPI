package com.example.StartOrBenchAPI.fantasy.season;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Lays out a regular-season round robin with the circle method. Pure: no database, so it is tested on its own.
 * With N teams (N even) a full cycle is N-1 weeks in which every pair meets once and every team plays every week.
 * Seasons longer than a cycle repeat it with home and away swapped.
 */
final class ScheduleBuilder {

    /** One game of one week. */
    record Pairing(UUID home, UUID away) {}

    private ScheduleBuilder() {
    }

    /**
     * Returns {@code weeks} weeks (index 0 is the first scheduled week), each with N/2 pairings.
     * The input order decides who plays whom, so pass the teams in a stable order.
     * Throws IllegalArgumentException for an odd or too-small team count or a non-positive week count.
     */
    static List<List<Pairing>> roundRobin(List<UUID> teams, int weeks) {
        int n = teams.size();
        if (n < 2 || n % 2 != 0) {
            throw new IllegalArgumentException("A schedule needs an even number of teams, at least 2 (got " + n + ")");
        }
        if (weeks < 1) {
            throw new IllegalArgumentException("A schedule needs at least one week");
        }

        int roundsPerCycle = n - 1;
        List<List<Pairing>> cycle = new ArrayList<>(roundsPerCycle);
        List<UUID> ring = new ArrayList<>(teams);
        for (int round = 0; round < roundsPerCycle; round++) {
            List<Pairing> games = new ArrayList<>(n / 2);
            for (int i = 0; i < n / 2; i++) {
                UUID a = ring.get(i);
                UUID b = ring.get(n - 1 - i);
                // alternate sides so nobody is home (or away) every week
                games.add((round + i) % 2 == 0 ? new Pairing(a, b) : new Pairing(b, a));
            }
            cycle.add(games);
            // keep the first team fixed and rotate the rest one place
            ring.add(1, ring.remove(n - 1));
        }

        List<List<Pairing>> season = new ArrayList<>(weeks);
        for (int week = 0; week < weeks; week++) {
            boolean swapSides = (week / roundsPerCycle) % 2 == 1;
            List<Pairing> games = cycle.get(week % roundsPerCycle);
            season.add(swapSides ? games.stream().map(g -> new Pairing(g.away(), g.home())).toList() : games);
        }
        return season;
    }
}
