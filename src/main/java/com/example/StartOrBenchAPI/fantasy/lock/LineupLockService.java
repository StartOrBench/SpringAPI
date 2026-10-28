package com.example.StartOrBenchAPI.fantasy.lock;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * Says which players and defenses are locked for a league week: those whose NFL team's game has begun (see
 * {@link LockRules}). Time comes from the database's now() so no client or JVM clock can move the lock. Callers
 * take the league row lock first, so the check and the write that follows it can't be split by settlement's week
 * advance (lock order: league row, then roster rows).
 */
@Service
public class LineupLockService {
    private static final Logger log = LoggerFactory.getLogger(LineupLockService.class);

    /** The locked players and defenses among the ones asked about. */
    public record Locked(Set<UUID> players, Set<UUID> defs) {
        public boolean isEmpty() {
            return players.isEmpty() && defs.isEmpty();
        }

        public boolean hasPlayer(UUID id) {
            return players.contains(id);
        }

        public boolean hasDef(UUID id) {
            return defs.contains(id);
        }
    }

    private final LineupLockRepository repo;
    private final Supplier<OffsetDateTime> clock;

    @Autowired
    public LineupLockService(LineupLockRepository repo) {
        this(repo, repo::dbNow);
    }

    /** For tests: a clock that stands in for the database's now(). */
    public LineupLockService(LineupLockRepository repo, Supplier<OffsetDateTime> clock) {
        this.repo = repo;
        this.clock = clock;
    }

    /** The current time as the lock sees it. */
    public OffsetDateTime now() {
        return clock.get();
    }

    public Locked lockedAmong(int season, int week, Collection<UUID> playerIds, Collection<UUID> defIds) {
        if (playerIds.isEmpty() && defIds.isEmpty()) {
            return new Locked(Set.of(), Set.of());
        }
        List<LineupLockRepository.AssetTeam> assets = repo.assetTeams(playerIds, defIds);
        Set<String> teams = new HashSet<>();
        assets.forEach(a -> teams.add(a.nflTeam()));
        Map<String, TeamGameState> states = repo.teamStates(season, week, teams, now());

        Set<UUID> lockedPlayers = new HashSet<>();
        Set<UUID> lockedDefs = new HashSet<>();
        for (LineupLockRepository.AssetTeam a : assets) {
            TeamGameState state = states.get(a.nflTeam());
            if (state == null) {
                continue; // not an NFL team we know: nothing to lock
            }
            if (LockRules.isLocked(state, week)) {
                if (LockRules.lockedByMissingGame(state, week)) {
                    log.warn("Locking {} for season {} week {}: no scoreboard game for the team after the week began",
                            a.nflTeam(), season, week);
                }
                if (a.playerId() != null) {
                    lockedPlayers.add(a.playerId());
                } else {
                    lockedDefs.add(a.defId());
                }
            }
        }
        return new Locked(lockedPlayers, lockedDefs);
    }
}
