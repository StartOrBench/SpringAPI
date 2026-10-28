package com.example.StartOrBenchAPI.fantasy.draft;

import com.example.StartOrBenchAPI.fantasy.draft.dto.CreateDraftDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftOrderEntryDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftPickDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftStateDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.AvailablePlayerDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.MakePickDto;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.season.DraftCompletedEvent;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Native-league drafts: create, set the pick order, start, pick. Every state-changing method is one
 * transaction that first row-locks the league's draft, so order edits, the start and picks run one at
 * a time. Caller authorization for the commissioner actions happens in the controller; picks check whose
 * turn it is here.
 * Throws ResponseStatusException: 400 bad request, 403 not your pick, 404 not found, 409 not allowed in this state.
 */
@Service
public class DraftService {
    /** Positions the available-players list can be filtered by; DEF is a team defense. */
    static final Set<String> POSITIONS = Set.of("QB", "RB", "WR", "TE", "K", "DEF");

    private final DraftRepository draftRepo;
    private final FantasyLeagueRepository leagueRepo;
    private final LeagueEventRepository eventRepo;
    private final SeasonRepository seasonRepo;
    private final ApplicationEventPublisher events;

    public DraftService(DraftRepository draftRepo, FantasyLeagueRepository leagueRepo, LeagueEventRepository eventRepo,
                        SeasonRepository seasonRepo, ApplicationEventPublisher events) {
        this.draftRepo = draftRepo;
        this.leagueRepo = leagueRepo;
        this.eventRepo = eventRepo;
        this.seasonRepo = seasonRepo;
        this.events = events;
    }

    /**
     * Creates the league's draft with one round per roster spot (the league's max roster size, re-read when it starts).
     * 404 if no such league; 409 for an imported league (its draft belongs to the provider) or if
     * the league already has a draft.
     */
    @Transactional
    public DraftDto createDraft(Long leagueId, CreateDraftDto request) {
        FantasyLeagueDto league = leagueRepo.findById(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));
        if (!"SOB".equals(league.provider())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Imported leagues are drafted on their provider");
        }
        if (draftRepo.findByLeague(leagueId).isPresent()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This league already has a draft");
        }

        Long draftId;
        try {
            draftId = draftRepo.insertDraft(leagueId, request.draftType(), league.rosterSize(), request.scheduledAt());
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This league already has a draft");
        }
        return draftRepo.findByLeague(leagueId)
                .filter(d -> d.draftId().equals(draftId))
                .orElseThrow(() -> new IllegalStateException("Draft vanished after insert"));
    }

    /** Removes a draft that hasn't started, e.g. to recreate it with a different type. 404, or 409 once started. */
    @Transactional
    public void deleteDraft(Long leagueId) {
        DraftDto draft = lockNotStarted(leagueId);
        draftRepo.deleteDraft(draft.draftId());
    }

    /**
     * Sets the first-round pick order. teamIds must be exactly the league's current teams, each once.
     * 400 if not; 404 no draft; 409 once started.
     */
    @Transactional
    public List<DraftOrderEntryDto> setOrder(Long leagueId, List<UUID> teamIds) {
        DraftDto draft = lockNotStarted(leagueId);

        Set<UUID> leagueTeams = new HashSet<>(draftRepo.findTeamIds(leagueId));
        if (teamIds.size() != leagueTeams.size() || !leagueTeams.equals(new HashSet<>(teamIds))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "teamIds must list every team in the league exactly once");
        }

        draftRepo.replaceOrder(draft.draftId(), teamIds);
        return draftRepo.findOrder(draft.draftId());
    }

    /** Sets a random pick order over the league's current teams. */
    @Transactional
    public List<DraftOrderEntryDto> randomizeOrder(Long leagueId) {
        DraftDto draft = lockNotStarted(leagueId);

        List<UUID> teams = new ArrayList<>(draftRepo.findTeamIds(leagueId));
        Collections.shuffle(teams);
        draftRepo.replaceOrder(draft.draftId(), teams);
        return draftRepo.findOrder(draft.draftId());
    }

    /**
     * Starts the draft: creates every pick from the order (snake or linear) and puts the first team on the
     * clock. 404 no draft; 409 if already started, the league isn't full or has an odd team count, or the saved order
     * doesn't cover the league's teams (set or re-set it).
     */
    @Transactional
    public DraftDto startDraft(Long leagueId, UUID actorId) {
        DraftDto draft = lockNotStarted(leagueId);
        FantasyLeagueDto league = leagueRepo.findById(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));

        List<UUID> teams = draftRepo.findTeamIds(leagueId);
        if (teams.size() != league.numTeams()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The league needs all " + league.numTeams() + " teams before drafting (has " + teams.size() + ")");
        }

        // a season is a round robin: every team needs an opponent each week
        if (league.numTeams() < 2 || league.numTeams() % 2 != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "A league needs an even number of teams, at least 2, to play a season (has " + league.numTeams() + ")");
        }

        List<UUID> order = draftRepo.findOrder(draft.draftId()).stream().map(DraftOrderEntryDto::teamId).toList();
        if (order.size() != teams.size() || !new HashSet<>(order).equals(new HashSet<>(teams))) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Set the draft order for all teams before starting");
        }

        // one round per roster spot, using the roster rules as they stand now (they can change before the start)
        int rounds = league.rosterSize();
        draftRepo.insertPicks(draft.draftId(), buildPicks(draft.draftType(), order, rounds));
        draftRepo.markStarted(draft.draftId(), rounds);
        seasonRepo.setStatus(leagueId, "DRAFTING");
        eventRepo.record(leagueId, LeagueEventType.DRAFT_STARTED, actorId, null, false,
                Map.of("draftType", draft.draftType().name(), "rounds", rounds, "teams", teams.size()));

        return draftRepo.findByLeague(leagueId)
                .orElseThrow(() -> new IllegalStateException("Draft vanished after start"));
    }

    /**
     * Makes the pick on the clock. Allowed for the owner of the team on the clock, the league's commissioner
     * (to pick for a stalled team) and admins. Picks go to the team's roster on the bench; the last pick
     * completes the draft.
     * 400 unless exactly one valid asset is sent; 403 if it isn't the caller's pick; 404 no draft;
     * 409 if the draft isn't in progress or the asset is already taken.
     */
    @Transactional
    public DraftPickDto makePick(Long leagueId, UUID actorId, boolean admin, MakePickDto request) {
        DraftDto draft = draftRepo.lockByLeague(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Draft not found"));
        if (draft.status() != DraftStatus.IN_PROGRESS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The draft is not in progress");
        }

        DraftPickDto onTheClock = draftRepo.findCurrentPick(draft.draftId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT, "Every pick has been made"));

        boolean owner = draftRepo.findTeamOwner(onTheClock.teamId()).map(actorId::equals).orElse(false);
        if (!owner && !admin && !leagueRepo.isCommissioner(leagueId, actorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "It's not your pick");
        }

        UUID playerId = request.playerId();
        UUID defId = request.defId();
        if ((playerId == null) == (defId == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Send exactly one of playerId or defId");
        }
        if (playerId != null && !draftRepo.playerIsDraftable(playerId)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "That player isn't draftable (must be an active QB, RB, WR, TE or K)");
        }
        if (defId != null && !draftRepo.defenseExists(defId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Defense not found");
        }
        if (draftRepo.isTaken(draft.draftId(), leagueId, playerId, defId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That player has already been drafted");
        }

        try {
            draftRepo.makePick(draft.draftId(), onTheClock.pickNo(), playerId, defId, actorId);
        } catch (DuplicateKeyException e) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "That player has already been drafted");
        }
        draftRepo.addToRoster(onTheClock.teamId(), playerId, defId);

        if (draftRepo.countRemaining(draft.draftId()) == 0) {
            draftRepo.markCompleted(draft.draftId());
            eventRepo.record(leagueId, LeagueEventType.DRAFT_COMPLETED, actorId, null, false,
                    Map.of("draftType", draft.draftType().name(), "rounds", draft.rounds()));
            seasonRepo.setStatus(leagueId, "DRAFT_COMPLETE");
            // the schedule is generated after this transaction commits, so a failure there can't undo the pick
            events.publishEvent(new DraftCompletedEvent(leagueId));
        }

        return draftRepo.findPicks(draft.draftId(), onTheClock.pickNo() - 1).stream().findFirst()
                .orElseThrow(() -> new IllegalStateException("Pick vanished after insert"));
    }

    /** The draft's current state; picks are those after afterPick (0 for all). 404 if the league has no draft. */
    @Transactional(readOnly = true)
    public DraftStateDto getState(Long leagueId, int afterPick) {
        DraftDto draft = draftRepo.findByLeague(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Draft not found"));

        DraftPickDto current = draft.status() == DraftStatus.IN_PROGRESS
                ? draftRepo.findCurrentPick(draft.draftId()).orElse(null)
                : null;
        return new DraftStateDto(draft, draftRepo.findOrder(draft.draftId()), current,
                draftRepo.findPicks(draft.draftId(), Math.max(afterPick, 0)));
    }

    /**
     * Players and defenses still available to draft, best first by last season's points. position is one of
     * QB/RB/WR/TE/K/DEF (case-insensitive) or null for all. 400 for an unknown position or bad paging; 404 no league.
     */
    @Transactional(readOnly = true)
    public List<AvailablePlayerDto> available(Long leagueId, String position, int page, int size) {
        FantasyLeagueDto league = leagueRepo.findById(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));

        String pos = position == null || position.isBlank() ? null : position.strip().toUpperCase();
        if (pos != null && !POSITIONS.contains(pos)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown position: " + position);
        }

        Long draftId = draftRepo.findByLeague(leagueId).map(DraftDto::draftId).orElse(-1L);
        try {
            return draftRepo.findAvailable(league.season() - 1, pos, draftId, leagueId, page, size);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /**
     * Lays out every pick of a draft. Rounds run 1..rounds; within a round the teams go in order, and a SNAKE
     * draft reverses the order on even rounds. pickNo counts overall from 1; slot is the team's first-round
     * position (1-based).
     */
    static List<PickSlot> buildPicks(DraftType type, List<UUID> orderedTeams, int rounds) {
        int n = orderedTeams.size();
        List<PickSlot> picks = new ArrayList<>(n * rounds);
        for (int round = 1; round <= rounds; round++) {
            boolean reversed = type == DraftType.SNAKE && round % 2 == 0;
            for (int i = 0; i < n; i++) {
                int slotIndex = reversed ? n - 1 - i : i;
                picks.add(new PickSlot((round - 1) * n + i + 1, round, slotIndex + 1, orderedTeams.get(slotIndex)));
            }
        }
        return picks;
    }

    /** Locks the league's draft and requires it to exist (404) and not have started (409). */
    private DraftDto lockNotStarted(Long leagueId) {
        DraftDto draft = draftRepo.lockByLeague(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Draft not found"));
        if (draft.status() != DraftStatus.NOT_STARTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The draft has already started");
        }
        return draft;
    }
}
