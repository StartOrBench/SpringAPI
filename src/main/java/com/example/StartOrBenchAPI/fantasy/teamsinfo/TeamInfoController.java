package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Handles HTTP requests for fantasy team info data. */
@RestController
@RequestMapping("/fantasy/teams")
public class TeamInfoController {
    private final TeamInfoRepository repo;

    public TeamInfoController(TeamInfoRepository repo) {
        this.repo = repo;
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
}
