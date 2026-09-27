package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamStandingsDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Handles HTTP requests for fantasy team info data. */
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
    @GetMapping("/{userTeamId}")
    public ResponseEntity<TeamInfoDto> getById(@PathVariable UUID userTeamId) {
        return repo.findById(userTeamId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** GET /fantasy/teams?userId={userId} — returns all teams belonging to the given user. */
    @GetMapping(params = "userId")
    public List<TeamInfoDto> getByUserId(@RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }

    /** POST /fantasy/teams/standings/batch — upserts weekly standings for 3rd party fantasy leagues.
     * Body is a bare JSON array of teams. Returns the number of rows upserted, or 400 if the list is
     * empty, a team is invalid, or a league_id doesn't exist.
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
