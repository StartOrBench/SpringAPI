package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.draft.DraftRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.JoinCodeDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.LeagueUpdateDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.UpdateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetV1;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class LeagueService {
    private final FantasyLeagueRepository repo;
    private final TeamInfoRepository teamInfoRepo;
    private final ScoringEngine scoringEngine;
    private final LeagueEventRepository eventRepo;
    private final DraftRepository draftRepo;
    private final UserRepository userRepo;

    // excludes 0/O, 1/I/L so a shared code can't be misread
    private static final String JOIN_CODE_ALPHABET = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int JOIN_CODE_LENGTH = 8;
    private static final SecureRandom JOIN_CODE_RANDOM = new SecureRandom();

    public LeagueService(
            FantasyLeagueRepository repo,
            TeamInfoRepository teamInfoRepo,
            ScoringEngine scoringEngine,
            LeagueEventRepository eventRepo,
            DraftRepository draftRepo,
            UserRepository userRepo) {
        this.repo = repo;
        this.teamInfoRepo = teamInfoRepo;
        this.scoringEngine = scoringEngine;
        this.eventRepo = eventRepo;
        this.draftRepo = draftRepo;
        this.userRepo = userRepo;
    }

    // Create New League
    @Transactional
    public Optional<FantasyLeagueDto> createNewLeague( UUID commissionerId, CreateLeagueDto request){

        if ( request.leagueName() == null || request.leagueName().isBlank() ){
            throw new IllegalArgumentException("League name required");
        }

        RulesetV1 rules = RulesetPresets.build(request.rosterPreset(), request.scoringPreset());

        NewLeagueDto newLeague = new NewLeagueDto(
            commissionerId,
            request.season(),
            request.leagueName(),
            request.visibility(),
            request.joinPolicy(),
            rules.roster().maxRosterSize(),
            request.numTeams(),
            rules
        );

        Optional<FantasyLeagueDto> createdLeague = repo.createNewLeague(newLeague);
        if (createdLeague.isEmpty()) {
            return Optional.empty();
        }

        FantasyLeagueDto league = createdLeague.get();
        TeamInfoDto commissionerTeam = teamInfoRepo.createTeam(
                league.leagueId(),
                commissionerId,
                request.commissionerTeamNames())
                .orElseThrow(() -> new IllegalStateException("Unable to create commissioner team"));

        eventRepo.record(league.leagueId(), LeagueEventType.LEAGUE_CREATED, commissionerId, commissionerId, false,
                Map.of("leagueName", league.leagueName(), "commissionerUsername", commissionerTeam.ownerName()));

        return createdLeague;
    }

    /**
     * Applies a commissioner's edits to a league. Caller authorization happens in the controller;
     * this enforces what's allowed to change: only native (SOB) leagues, no shrinking below the
     * current team count, and no ruleset changes once the season is underway, and no team-count or roster/scoring changes once the draft has started.
     * Throws ResponseStatusException: 400 bad request, 404 no such league, 409 not allowed in this state.
     */
    @Transactional
    public FantasyLeagueDto updateLeague(Long leagueId, UpdateLeagueDto request) {
        FantasyLeagueDto league = repo.findById(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));

        if (!"SOB".equals(league.provider())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Imported leagues are managed by their provider and can't be edited here");
        }

        boolean hasRoster = request.rosterPreset() != null;
        boolean hasScoring = request.scoringPreset() != null;
        if (hasRoster != hasScoring) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "rosterPreset and scoringPreset must be sent together");
        }

        RulesetV1 rules = null;
        Integer maxRosterSize = null;
        if (hasRoster) {
            if (draftRepo.isDraftStarted(leagueId)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Roster and scoring rules can't change once the draft has started");
            }
            if (league.currentWeek() != null && league.currentWeek() > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT,
                        "Roster and scoring rules can't change once the season has started");
            }
            rules = RulesetPresets.build(request.rosterPreset(), request.scoringPreset());
            maxRosterSize = rules.roster().maxRosterSize();
        }

        if (request.numTeams() != null && request.numTeams() != league.numTeams()
                && draftRepo.isDraftStarted(leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "numTeams can't change once the draft has started");
        }
        if (request.numTeams() != null && request.numTeams() < repo.countTeams(leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "numTeams can't be lower than the number of teams already in the league");
        }

        LeagueUpdateDto update = new LeagueUpdateDto(
                request.leagueName() == null ? null : request.leagueName().strip(),
                request.visibility(), request.joinPolicy(), request.numTeams(), maxRosterSize, rules);

        return repo.updateLeague(leagueId, update)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));
    }

    /**
     * Deletes a league and everything scoped to it (teams, rosters, schedule, matchups).
     * Caller authorization happens in the controller. 404 if the league doesn't exist.
     */
    @Transactional
    public void deleteLeague(Long leagueId) {
        if (!repo.deleteLeague(leagueId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found");
        }
    }

    /**
     * Generates (or rotates) the league's shareable join code. Only native (SOB) leagues.
     * Caller authorization happens in the controller.
     * Throws ResponseStatusException: 404 no such league, 409 imported league.
     */
    @Transactional
    public JoinCodeDto createOrRotateJoinCode(Long leagueId) {
        FantasyLeagueDto league = repo.findById(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));
        if (!"SOB".equals(league.provider())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Imported leagues can't take invites; their members come from the provider");
        }

        for (int attempt = 0; attempt < 5; attempt++) {
            String code = generateJoinCode();
            try {
                repo.setJoinCode(leagueId, code);
                return new JoinCodeDto(code);
            } catch (DuplicateKeyException e) {
                // collided with another league's code; vanishingly unlikely, just try again
            }
        }
        throw new IllegalStateException("Unable to generate a unique join code");
    }

    /** The league's current join code, or null if none is set. 404 if the league doesn't exist. */
    public JoinCodeDto getJoinCode(Long leagueId) {
        if (repo.findById(leagueId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found");
        }
        return new JoinCodeDto(repo.findJoinCode(leagueId).orElse(null));
    }

    /** Disables code-based joining for the league. 404 if the league doesn't exist. */
    @Transactional
    public void clearJoinCode(Long leagueId) {
        if (repo.findById(leagueId).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found");
        }
        repo.clearJoinCode(leagueId);
    }

    private static String generateJoinCode() {
        StringBuilder code = new StringBuilder(JOIN_CODE_LENGTH);
        for (int i = 0; i < JOIN_CODE_LENGTH; i++) {
            code.append(JOIN_CODE_ALPHABET.charAt(JOIN_CODE_RANDOM.nextInt(JOIN_CODE_ALPHABET.length())));
        }
        return code.toString();
    }

    /**
     * Joins the league identified by this code immediately, creating a team for the caller — unlike
     * league_invites, there's no per-invitee approval step.
     * Throws ResponseStatusException: 404 unknown code, 409 draft started, already a member, or full.
     */
    @Transactional
    public TeamInfoDto joinByCode(UUID userId, String code, String teamName) {
        Long leagueId = repo.findLeagueIdByJoinCode(code.strip().toUpperCase())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid invite code"));

        // row-locks the league so two joins can't both take the last slot
        int numTeams = repo.lockNumTeams(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid invite code"));

        if (draftRepo.isDraftStarted(leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The draft has started; the league is closed to new teams");
        }
        if (teamInfoRepo.isLeagueMember(userId, leagueId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "You're already in this league");
        }
        if (repo.countTeams(leagueId) >= numTeams) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The league is full");
        }

        String name = teamName.strip();
        TeamInfoDto team = teamInfoRepo.createTeam(leagueId, userId, name)
                .orElseThrow(() -> new IllegalStateException("Unable to create team for invited user"));

        String username = userRepo.findById(userId).map(UserDto::username).orElse(null);
        eventRepo.record(leagueId, LeagueEventType.MEMBER_JOINED, userId, userId, false,
                payload("username", username, "teamName", name));

        return team;
    }

    /** Builds an event payload from key/value pairs, skipping null values. */
    private static Map<String, Object> payload(Object... keysAndValues) {
        Map<String, Object> result = new java.util.HashMap<>();
        for (int i = 0; i < keysAndValues.length; i += 2) {
            if (keysAndValues[i + 1] != null) {
                result.put((String) keysAndValues[i], keysAndValues[i + 1].toString());
            }
        }
        return result;
    }
}
