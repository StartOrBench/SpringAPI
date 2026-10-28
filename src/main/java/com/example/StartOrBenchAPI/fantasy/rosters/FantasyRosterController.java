package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosteredAssetDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterUpdateDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataIntegrityViolationException;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterUpdateDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Handles HTTP requests for fantasy roster data.
 *
 * Ownership model: rosters belong to a league, not just a user, so visibility is scoped to
 * "shares a league with the target team" rather than "is the target user" — teammates need to
 * see each other's rosters (trades, waivers, etc). @TeamInfoRepository#isLeagueMate/#isLeagueMember
 * do that check against fantasy_team_info. The JWT subject (userId string) is the
 * @AuthenticationPrincipal, per JwtUtil/JwtAuthenticationFilter.
 */
@RestController
@RequestMapping("/fantasy/rosters")
public class FantasyRosterController {
    private final FantasyRosterRepository repo;
    private final FantasyRosterService service;

    public FantasyRosterController(FantasyRosterRepository repo, FantasyRosterService service) {
        this.repo = repo;
        this.service = service;
    }

    /** GET /fantasy/rosters/{id} — returns the roster entry by surrogate ID, or 404 if not found. */
    @PostAuthorize("returnObject.body == null or hasRole('ADMIN') "
            + "or @teamInfoRepository.isLeagueMate(T(java.util.UUID).fromString(principal), returnObject.body.rosterId())")
    @GetMapping("/{id}")
    public ResponseEntity<FantasyRosterDto> getById(@PathVariable int id) {
        return repo.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** GET /fantasy/rosters?rosterId={rosterId} — returns all entries for the given roster UUID. */
    @PreAuthorize("hasRole('ADMIN') or @teamInfoRepository.isLeagueMate(T(java.util.UUID).fromString(principal), #rosterId)")
    @GetMapping(params = "rosterId")
    public List<FantasyRosterDto> getByRosterId(@AuthenticationPrincipal String principal, @RequestParam UUID rosterId) {
        return repo.findByRosterId(rosterId);
    }

    /** GET /fantasy/rosters/{userId}/{teamId} — returns one user's roster for one fantasy team. */
    @PreAuthorize("hasRole('ADMIN') or @teamInfoRepository.isLeagueMate(T(java.util.UUID).fromString(principal), #teamId)")
    @GetMapping("/{userId}/{teamId}")
    public List<FantasyRosterDto> getByUserIdAndTeamId(
            @AuthenticationPrincipal String principal,
            @PathVariable UUID userId,
            @PathVariable UUID teamId) {
        return repo.findByUserIdAndRosterId(userId, teamId);
    }

    /**
     * GET /fantasy/rosters?userId={userId} — returns every roster entry belonging to the given user,
     * across all of that user's leagues. Not league-scoped, so it can't be opened up to league mates
     * without leaking rosters from leagues the caller isn't in — stays self/ADMIN only.
     */
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == principal")
    @GetMapping(params = "userId")
    public List<FantasyRosterDto> getByUserId(@AuthenticationPrincipal String principal, @RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }

    /** POST /fantasy/rosters/batch — replaces daily rosters for 3rd party fantasy leagues.
     * Body is a bare JSON array of roster rows, one per player. Every roster_id in the batch is cleared and
     * refilled; rosters not in the batch are untouched. Returns the number of rows inserted, or 400 if the list
     * is empty, a row is invalid, or a roster/player/defense id doesn't exist.
     */
    @PostMapping("/batch")
    public ResponseEntity<Integer> postLeagueRosterBatch(
            @RequestBody @NotEmpty List<@Valid RosterUpdateDto> rosters)
    {
        try
        {
            return ResponseEntity.ok(service.replaceFantasyRosters(rosters));
        }
        catch (DataIntegrityViolationException e)
        {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * GET /fantasy/rosters?userId={userId}&leagueId={leagueId} — returns the roster (with player/defense
     * names) for the given user's team in the given league. A user can own teams in multiple leagues, so
     * both params are required to scope to a single team. Any member of that league can view it.
     */
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == principal "
            + "or @teamInfoRepository.isLeagueMember(T(java.util.UUID).fromString(principal), #leagueId)")
    @GetMapping(params = {"userId", "leagueId"})
    public List<RosterPlayerDto> getByUserIdAndLeagueId(
            @AuthenticationPrincipal String principal,
            @RequestParam UUID userId,
            @RequestParam Long leagueId) {
        return repo.findByUserIdAndLeagueId(userId, leagueId);
    }

    /**
     * GET /fantasy/rosters?leagueId={leagueId} — every player and defense rostered by any team in the league;
     * anyone else is a free agent. Any member of that league can view it. With userId too, the mapping above wins.
     */
    @PreAuthorize("hasRole('ADMIN') or @teamInfoRepository.isLeagueMember(T(java.util.UUID).fromString(principal), #leagueId)")
    @GetMapping(params = "leagueId")
    public List<RosteredAssetDto> getAssetsByLeagueId(@RequestParam Long leagueId) {
        return repo.findAssetsByLeagueId(leagueId);
    }
}
