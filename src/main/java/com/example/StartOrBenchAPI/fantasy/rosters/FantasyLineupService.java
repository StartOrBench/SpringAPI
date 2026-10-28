package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.lock.LineupLockService;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.SetLineupDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.fantasy.season.SeasonLeague;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Sets which players a native-league team starts. The owner picks the full set of starters; the service checks
 * they're all on the team's roster and fit the league's lineup slots, then saves it as is_starter on the roster (and, once the season is on, as the current week's lineup).
 * Once the season is on, a player whose NFL game this week has started is locked: a lineup that benches a locked
 * starter, starts a locked bench player or leaves a locked starter out is refused (409) and changes nothing. The
 * check and the write run under the league row lock (same lock as settlement and trades) and the database clock.
 * Caller authorization (team owner / ADMIN) happens in the controller.
 * Throws ResponseStatusException: 400 invalid lineup, 404 no such team, 409 imported league or a locked player.
 */
@Service
public class FantasyLineupService {
    /** Positions that can fill a lineup slot (see RosterConfig); DEF is a team defense. */
    private static final Set<String> STARTABLE = Set.of("QB", "RB", "WR", "TE", "K", "DEF");

    private final FantasyRosterRepository rosterRepo;
    private final TeamInfoRepository teamInfoRepo;
    private final FantasyLeagueRepository leagueRepo;
    private final SeasonRepository seasonRepo;
    private final LineupLockService lockService;
    private final ObjectMapper objectMapper;

    public FantasyLineupService(
            FantasyRosterRepository rosterRepo,
            TeamInfoRepository teamInfoRepo,
            FantasyLeagueRepository leagueRepo,
            SeasonRepository seasonRepo,
            LineupLockService lockService,
            ObjectMapper objectMapper) {
        this.rosterRepo = rosterRepo;
        this.teamInfoRepo = teamInfoRepo;
        this.leagueRepo = leagueRepo;
        this.seasonRepo = seasonRepo;
        this.lockService = lockService;
        this.objectMapper = objectMapper;
    }

    /**
     * Makes exactly the requested players and defenses the team's starters (everyone else is benched) and
     * returns the team's roster, starters first. An empty lineup benches everyone.
     */
    @Transactional
    public List<RosterPlayerDto> setLineup(UUID teamId, SetLineupDto request) {
        TeamInfoDto team = teamInfoRepo.findById(teamId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Team not found"));
        FantasyLeagueDto league = leagueRepo.findById(team.leagueId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));

        if (!"SOB".equals(league.provider())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Lineups for imported leagues are set on their provider");
        }

        RosterConfig slots = rosterConfig(league);
        List<UUID> playerIds = request.playerIds() == null ? List.of() : request.playerIds();
        List<UUID> defIds = request.defIds() == null ? List.of() : request.defIds();
        if (new HashSet<>(playerIds).size() != playerIds.size() || new HashSet<>(defIds).size() != defIds.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each player or defense can be listed once");
        }

        // lock order: league row first (it also serializes against settlement moving the week on), then the roster rows
        SeasonLeague season = seasonRepo.lockLeague(league.leagueId()).orElse(null);
        boolean inSeason = season != null && "IN_SEASON".equals(season.status()) && season.currentWeek() != null;

        // lock first, so the roster can't change between checking the lineup and saving it
        List<RosterPlayerDto> roster = rosterRepo.lockRosterForLineup(teamId);
        Map<UUID, RosterPlayerDto> byPlayer = new HashMap<>();
        Map<UUID, RosterPlayerDto> byDef = new HashMap<>();
        for (RosterPlayerDto entry : roster) {
            if (entry.playerId() != null) byPlayer.put(entry.playerId(), entry);
            if (entry.defId() != null) byDef.put(entry.defId(), entry);
        }

        List<RosterPlayerDto> starters = new ArrayList<>();
        for (UUID id : playerIds) {
            starters.add(requireOnRoster(byPlayer.get(id), "player " + id));
        }
        for (UUID id : defIds) {
            starters.add(requireOnRoster(byDef.get(id), "defense " + id));
        }

        try {
            validateLineup(slots, starters.stream().map(RosterPlayerDto::position).toList());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }

        if (inSeason) {
            requireNoLockedChange(teamId, season, roster, starters);
        }

        rosterRepo.setStarters(teamId, starters.stream().map(RosterPlayerDto::id).toList());
        // in season the current week's lineup is what gets scored: keep it in step with is_starter, same transaction
        if (inSeason) {
            seasonRepo.snapshotLineup(teamId, season.season(), season.currentWeek());
        }
        return rosterRepo.findDetailedByTeamId(teamId);
    }

    /**
     * Compares the submitted starters with the persisted lineup for the current week (the whole lineup, so leaving a
     * locked starter out counts as benching him) and refuses the change if it moves a locked player or defense.
     */
    private void requireNoLockedChange(UUID teamId, SeasonLeague season, List<RosterPlayerDto> roster,
                                       List<RosterPlayerDto> newStarters) {
        List<SeasonRepository.LineupRow> persisted = seasonRepo.weeklyLineup(teamId, season.season(), season.currentWeek());
        if (persisted.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This team has no lineup for week " + season.currentWeek() + " yet");
        }
        Set<String> before = new HashSet<>();
        persisted.stream().filter(SeasonRepository.LineupRow::starter).forEach(r -> before.add(key(r.playerId(), r.defId())));
        Set<String> after = new HashSet<>();
        newStarters.forEach(r -> after.add(key(r.playerId(), r.defId())));

        Set<String> changed = new HashSet<>(before);
        changed.addAll(after);
        Set<String> same = new HashSet<>(before);
        same.retainAll(after);
        changed.removeAll(same);
        if (changed.isEmpty()) {
            return;
        }

        List<RosterPlayerDto> moved = roster.stream().filter(r -> changed.contains(key(r.playerId(), r.defId()))).toList();
        LineupLockService.Locked locked = lockService.lockedAmong(season.season(), season.currentWeek(),
                moved.stream().map(RosterPlayerDto::playerId).filter(java.util.Objects::nonNull).toList(),
                moved.stream().map(RosterPlayerDto::defId).filter(java.util.Objects::nonNull).toList());
        if (!locked.isEmpty()) {
            String names = moved.stream()
                    .filter(r -> (r.playerId() != null && locked.hasPlayer(r.playerId())) || (r.defId() != null && locked.hasDef(r.defId())))
                    .map(RosterPlayerDto::playerName).reduce((a, b) -> a + ", " + b).orElse("a player");
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    names + " is locked: their game this week has started, so they can't be moved in or out of the lineup");
        }
    }

    private static String key(UUID playerId, UUID defId) {
        return playerId != null ? "P" + playerId : "D" + defId;
    }

    private static RosterPlayerDto requireOnRoster(RosterPlayerDto entry, String what) {
        if (entry == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The " + what + " isn't on this team's roster");
        }
        return entry;
    }

    private RosterConfig rosterConfig(FantasyLeagueDto league) {
        JsonNode rules = league.leagueRules();
        try {
            if (rules == null || rules.get("roster") == null) {
                throw new IllegalStateException("League " + league.leagueId() + " has no roster rules");
            }
            return objectMapper.treeToValue(rules.get("roster"), RosterConfig.class);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Unreadable roster rules for league " + league.leagueId(), e);
        }
    }

    /**
     * Checks that a set of starters, given by position, fits the league's lineup slots; throws
     * IllegalArgumentException with a user-readable reason if not. Fewer starters than slots is fine.
     * <p>
     * K and DEF only fill their own slots. QB/RB/WR/TE fill their own slots first; what's left over goes to
     * FLEX (RB/WR/TE only) and SUPERFLEX (any of the four). A leftover QB can only use a superflex slot, so
     * superflex has to cover leftover QBs first and what remains of it helps the leftover RB/WR/TE after FLEX.
     */
    static void validateLineup(RosterConfig slots, List<String> starterPositions) {
        Map<String, Integer> count = new HashMap<>();
        for (String position : starterPositions) {
            if (!STARTABLE.contains(position)) {
                throw new IllegalArgumentException("A " + position + " can't be started; lineups use QB, RB, WR, TE, K and DEF");
            }
            count.merge(position, 1, Integer::sum);
        }

        requireWithin("K", count.getOrDefault("K", 0), slots.k());
        requireWithin("DEF", count.getOrDefault("DEF", 0), slots.def());

        int qbOver = Math.max(0, count.getOrDefault("QB", 0) - slots.qb());
        int rbOver = Math.max(0, count.getOrDefault("RB", 0) - slots.rb());
        int wrOver = Math.max(0, count.getOrDefault("WR", 0) - slots.wr());
        int teOver = Math.max(0, count.getOrDefault("TE", 0) - slots.te());

        if (qbOver > slots.superflex()) {
            throw new IllegalArgumentException(slots.superflex() == 0
                    ? "Too many QBs: this league starts " + slots.qb() + " and has no superflex slot"
                    : "Too many QBs: this league starts " + slots.qb() + " plus " + slots.superflex() + " superflex");
        }
        int superflexLeft = slots.superflex() - qbOver;
        int flexOver = rbOver + wrOver + teOver;
        if (flexOver > slots.flex() + superflexLeft) {
            throw new IllegalArgumentException("Too many RB/WR/TE: this league starts " + slots.rb() + " RB, "
                    + slots.wr() + " WR, " + slots.te() + " TE and " + slots.flex() + " flex"
                    + (slots.superflex() > 0 ? " (+ " + slots.superflex() + " superflex)" : ""));
        }
    }

    private static void requireWithin(String position, int started, int slots) {
        if (started > slots) {
            throw new IllegalArgumentException("Too many " + position + ": this league starts " + slots);
        }
    }
}
