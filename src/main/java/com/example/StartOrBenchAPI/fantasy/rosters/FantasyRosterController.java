package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
// Needed for method-level security annotations:
// import org.springframework.security.access.prepost.PreAuthorize;
// import org.springframework.security.core.annotation.AuthenticationPrincipal;

import java.util.List;
import java.util.UUID;

/** Handles HTTP requests for fantasy roster data. */
@RestController
@RequestMapping("/fantasy/rosters")
public class FantasyRosterController {
    private final FantasyRosterRepository repo;

    public FantasyRosterController(FantasyRosterRepository repo) {
        this.repo = repo;
    }

    /** GET /fantasy/rosters/{id} — returns the roster entry by surrogate ID, or 404 if not found. */
    @GetMapping("/{id}")
    public ResponseEntity<FantasyRosterDto> getById(@PathVariable int id) {
        return repo.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** GET /fantasy/rosters?rosterId={rosterId} — returns all entries for the given roster UUID. */
    @GetMapping(params = "rosterId")
    public List<FantasyRosterDto> getByRosterId(@RequestParam UUID rosterId) {
        return repo.findByRosterId(rosterId);
    }

    /** GET /fantasy/rosters/{userId}/{teamId} — returns one user's roster for one fantasy team. */
    @GetMapping("/{userId}/{teamId}")
    public List<FantasyRosterDto> getByUserIdAndTeamId(
            @PathVariable UUID userId,
            @PathVariable UUID teamId) {
        return repo.findByUserIdAndRosterId(userId, teamId);
    }

    /** GET /fantasy/rosters?userId={userId} — returns all roster entries belonging to the given user. */
    // --- Method-level security example (ownership check) ---
    // URL rules in SecurityConfig can only check role; they can't check "is this the right user's data".
    // That's what @PreAuthorize is for. It runs after the URL rule passes.
    //
    // The JWT subject is the userId string (set in JwtUtil.generateToken).
    // JwtAuthenticationFilter sets it as the Authentication principal, so
    // @AuthenticationPrincipal resolves to that userId string.
    //
    // @PreAuthorize("hasRole('ADMIN') or #userId.toString() == principal")
    // public List<FantasyRosterDto> getByUserId(@AuthenticationPrincipal String principal,
    //                                           @RequestParam UUID userId) {
    //     return repo.findByUserId(userId);
    // }
    //
    // With the annotation above: ADMINs can read anyone's roster; regular users can only read their own.
    // Without it (current state): any authenticated user can read any userId's roster.
    @GetMapping(params = "userId")
    public List<FantasyRosterDto> getByUserId(@RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }

    /**
     * GET /fantasy/rosters?userId={userId}&leagueId={leagueId} — returns the roster (with player/defense
     * names) for the given user's team in the given league. A user can own teams in multiple leagues, so
     * both params are required to scope to a single team.
     */
    @GetMapping(params = {"userId", "leagueId"})
    public List<RosterPlayerDto> getByUserIdAndLeagueId(@RequestParam UUID userId, @RequestParam Long leagueId) {
        return repo.findByUserIdAndLeagueId(userId, leagueId);
    }
}
