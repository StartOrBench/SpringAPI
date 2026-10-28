package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Chooses a team's first starters when the owner hasn't set a lineup: roster entries are taken in the order given
 * (draft order, earliest pick first) and fill each position's own slots, then FLEX (RB/WR/TE), then SUPERFLEX
 * (QB/RB/WR/TE). The result always fits the league's lineup slots. Pure and unit-tested.
 */
final class LineupDefaults {

    /** A roster entry as the picker sees it: the fantasy_rosters row id and its position (DEF for a defense). */
    record Candidate(int entryId, String position) {}

    private LineupDefaults() {
    }

    /** Returns the roster entry ids to start. */
    static Set<Integer> chooseStarters(RosterConfig slots, List<Candidate> inDraftOrder) {
        Map<String, Integer> room = new HashMap<>();
        room.put("QB", slots.qb());
        room.put("RB", slots.rb());
        room.put("WR", slots.wr());
        room.put("TE", slots.te());
        room.put("K", slots.k());
        room.put("DEF", slots.def());

        Set<Integer> chosen = new HashSet<>();
        List<Candidate> leftover = new ArrayList<>();
        for (Candidate c : inDraftOrder) {
            int left = room.getOrDefault(c.position(), 0);
            if (left > 0) {
                room.put(c.position(), left - 1);
                chosen.add(c.entryId());
            } else {
                leftover.add(c);
            }
        }

        int flex = slots.flex();
        int superflex = slots.superflex();
        for (Candidate c : leftover) {
            boolean flexEligible = Set.of("RB", "WR", "TE").contains(c.position());
            if (flexEligible && flex > 0) {
                flex--;
                chosen.add(c.entryId());
            }
        }
        for (Candidate c : leftover) {
            if (superflex > 0 && !chosen.contains(c.entryId()) && Set.of("QB", "RB", "WR", "TE").contains(c.position())) {
                superflex--;
                chosen.add(c.entryId());
            }
        }
        return chosen;
    }
}
