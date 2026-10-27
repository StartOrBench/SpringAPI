package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamStandingsDto;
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
 * Handles HTTP requests for fantasy team info data.
 *
 * Ownership model matches FantasyRosterController: a team belongs to a league, so any member of
 * that league can view it, not just its owner. The userId-only lookup spans all of a user's
 * leagues with nothing to scope by, so it stays self/ADMIN only.
 */
@RestController
@RequestMapping("/fantasy/teams")
public class TeamInfoController {
    private final TeamInfoRepository repo;
    private final TeamInfoService service;

    public TeamInfoController(TeamInfoRepository repo, TeamInfoService service) {
        this.repo = repo;
        this.service = service;
    }

    /** GET /fantasy/teams/{userTeamId} — returns the team info, or 404 if not found. */
    @PostAuthorize("returnObject.body == null or hasRole('ADMIN') "
            + "or @teamInfoRepository.isLeagueMate(T(java.util.UUID).fromString(principal), returnObject.body.userTeamId())")
    @GetMapping("/{userTeamId}")
    public ResponseEntity<TeamInfoDto> getById(@PathVariable UUID userTeamId) {
        return repo.findById(userTeamId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /fantasy/teams?userId={userId} — returns all teams belonging to the given user, across
     * all of that user's leagues. Not league-scoped, so it stays self/ADMIN only.
     */
    @PreAuthorize("hasRole('ADMIN') or #userId.toString() == principal")
    @GetMapping(params = "userId")
    public List<TeamInfoDto> getByUserId(@AuthenticationPrincipal String principal, @RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }

    /**
     * GET /fantasy/teams?leagueId={leagueId} — returns every team in the league, ordered by
     * standings (wins desc, losses asc, tot_points desc). League-scoped, so any member of the
     * league may read it, not just the team owner — same rule as {@link #getById}.
     */
    @PreAuthorize("hasRole('ADMIN') or "
            + "@teamInfoRepository.isLeagueMember(T(java.util.UUID).fromString(principal), #leagueId)")
    @GetMapping(params = "leagueId")
    public List<TeamInfoDto> getByLeagueId(@RequestParam Long leagueId) {
        return repo.findByLeagueId(leagueId);
    }

    /** POST /fantasy/teams/standings/batch — upserts weekly standings for 3rd party fantasy leagues.
     * Body is a bare JSON array of teams. Returns the number of rows upserted, or 400 if the list is
     * empty, a team is invalid, or a league_id doesn't exist. Restricted to the SERVICE role in SecurityConfig —
     * only the Python pipeline writes these.
     */
    @PostMapping("/standings/batch")
    public ResponseEntity<Integer> postLeagueStandingsBatch(
            @RequestBody @NotEmpty List<@Valid TeamStandingsDto> teams)
    {
        try
        {
            return ResponseEntity.ok(service.updateLeagueStandings(teams));
        }
        catch (DataIntegrityViolationException e)
        {
            return ResponseEntity.badRequest().build();
        }
    }
}
