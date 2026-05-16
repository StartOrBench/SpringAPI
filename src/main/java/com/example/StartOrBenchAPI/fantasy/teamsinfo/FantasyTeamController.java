package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.FantasyTeamInfoDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Handles HTTP requests for fantasy team info data. */
@RestController
@RequestMapping("/fantasy/teams")
public class FantasyTeamController {
    private final FantasyTeamRepository repo;

    public FantasyTeamController(FantasyTeamRepository repo) {
        this.repo = repo;
    }

    /** GET /fantasy/teams/{userTeamId} — returns the team info, or 404 if not found. */
    @GetMapping("/{userTeamId}")
    public ResponseEntity<FantasyTeamInfoDto> getById(@PathVariable UUID userTeamId) {
        return repo.findById(userTeamId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /** GET /fantasy/teams?userId={userId} — returns all teams belonging to the given user. */
    @GetMapping(params = "userId")
    public List<FantasyTeamInfoDto> getByUserId(@RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }
}
