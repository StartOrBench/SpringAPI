package com.example.StartOrBenchAPI.fantasy.schedule;

import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleRepository.Pairing;
import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleRepository.WeekHome;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.FinalScoreDto;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.MatchupUpdateDto;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.SchedulePairingDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Writes for imported (Sleeper/ESPN) leagues: each week's pairings (from the pipeline and from POST /import), then
 * their points and results (pipeline only). Native (SOB) leagues are refused; their schedule and settlement belong to
 * fantasy/season and fantasy/settlement. Both writes are all-or-nothing; a bad row throws IllegalArgumentException.
 */
@Service
public class ImportedScheduleService {
    private final ImportedScheduleRepository repo;

    public ImportedScheduleService(ImportedScheduleRepository repo) {
        this.repo = repo;
    }

    private record WeekKey(Long leagueId, int season, int week) {}

    private record PairKey(UUID home, UUID away) {}

    /**
     * Makes each week named in the batch hold exactly its pairings: creates the week if needed, drops stored games
     * that aren't in the batch (a commissioner edit), and inserts new ones. Unchanged games keep their points.
     * Weeks the batch doesn't name are left alone. Returns the number of games inserted.
     */
    @Transactional
    public int replacePairings(List<SchedulePairingDto> rows) {
        Map<WeekKey, List<SchedulePairingDto>> weeks = new LinkedHashMap<>();
        for (SchedulePairingDto row : rows) {
            weeks.computeIfAbsent(new WeekKey(row.leagueId(), row.season(), row.week()), k -> new ArrayList<>()).add(row);
        }
        Map<Long, Set<UUID>> teams = new HashMap<>();
        for (Map.Entry<WeekKey, List<SchedulePairingDto>> week : weeks.entrySet()) {
            Long leagueId = week.getKey().leagueId();
            validateWeek(week.getValue(), teams.computeIfAbsent(leagueId, this::requireImportedTeams), leagueId);
        }

        int inserted = 0;
        for (Map.Entry<WeekKey, List<SchedulePairingDto>> week : weeks.entrySet()) {
            WeekKey key = week.getKey();
            long scheduleId = repo.upsertScheduleWeek(key.leagueId(), key.season(), key.week());
            Set<PairKey> wanted = new LinkedHashSet<>();     // inserted in the provider's order
            week.getValue().forEach(r -> wanted.add(new PairKey(r.home(), r.away())));

            // deletes first, so a team moving to a new game never trips the one-game-per-week trigger
            Set<PairKey> kept = new HashSet<>();
            for (Pairing stored : repo.findPairings(scheduleId)) {
                PairKey pair = new PairKey(stored.home(), stored.away());
                if (wanted.contains(pair)) {
                    kept.add(pair);
                } else {
                    repo.deleteMatchup(stored.matchupId());
                }
            }
            for (PairKey pair : wanted) {
                if (!kept.contains(pair)) {
                    repo.insertPairing(scheduleId, pair.home(), pair.away());
                    inserted++;
                }
            }
        }
        return inserted;
    }

    /**
     * Updates the named matchups; returns how many were updated. A native league's or unknown matchup is skipped
     * (not counted) by the SQL rather than failing the batch.
     */
    @Transactional
    public int updateMatchups(List<MatchupUpdateDto> rows) {
        for (MatchupUpdateDto row : rows) {
            if (row.isEmpty()) {
                throw new IllegalArgumentException("Row for matchup " + row.matchupId()
                        + " must set points or a result");
            }
        }
        return repo.updateMatchups(rows);
    }

    /**
     * Stores finished games' points and result (H/A/T; a bye keeps P) for one imported league season, as POST /import
     * does with the provider's history. Games not stored yet are skipped. Returns the number of games updated.
     */
    @Transactional
    public int recordFinals(Long leagueId, int season, List<FinalScoreDto> finals) {
        Map<WeekHome, Long> ids = repo.findMatchupIds(leagueId, season);
        List<MatchupUpdateDto> rows = new ArrayList<>();
        for (FinalScoreDto game : finals) {
            Long matchupId = ids.get(new WeekHome(game.week(), game.home()));
            if (matchupId != null) {
                rows.add(new MatchupUpdateDto(matchupId, game.homePoints(), game.awayPoints(), result(game)));
            }
        }
        return rows.isEmpty() ? 0 : repo.updateMatchups(rows);
    }

    private static String result(FinalScoreDto game) {
        if (game.awayPoints() == null) {
            return null;
        }
        int cmp = game.homePoints().compareTo(game.awayPoints());
        return cmp == 0 ? "T" : cmp > 0 ? "H" : "A";
    }

    private Set<UUID> requireImportedTeams(Long leagueId) {
        String provider = repo.findProvider(leagueId)
                .orElseThrow(() -> new IllegalArgumentException("No league " + leagueId));
        if ("SOB".equals(provider)) {
            throw new IllegalArgumentException("League " + leagueId + " is native; its schedule isn't imported");
        }
        return repo.teamIds(leagueId);
    }

    /** Every team is the league's, no game pits a team against itself, and no team plays twice in the week. */
    private static void validateWeek(List<SchedulePairingDto> games, Set<UUID> leagueTeams, Long leagueId) {
        Set<UUID> seen = new HashSet<>();
        for (SchedulePairingDto game : games) {
            if (Objects.equals(game.home(), game.away())) {
                throw new IllegalArgumentException("Team " + game.home() + " can't play itself");
            }
            for (UUID team : new UUID[]{game.home(), game.away()}) {
                if (team == null) {
                    continue;
                }
                if (!leagueTeams.contains(team)) {
                    throw new IllegalArgumentException("Team " + team + " is not in league " + leagueId);
                }
                if (!seen.add(team)) {
                    throw new IllegalArgumentException("Team " + team + " plays twice in week " + game.week());
                }
            }
        }
    }
}
