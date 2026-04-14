package com.example.StartOrBenchAPI.sobUserTeams;

import com.example.StartOrBenchAPI.sobUserTeams.dto.SobUserTeam;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/user-teams")
public class SobUserTeamController {
    private final SobUserTeamRepository repo;

    public SobUserTeamController(SobUserTeamRepository repo) {
        this.repo = repo;
    }

    /**
     * GET /user-teams/{userTeamId} — returns the team, or 404 if not found.
     */
    @GetMapping("/{userTeamId}")
    public ResponseEntity<SobUserTeam> getById(@PathVariable UUID userTeamId) {
        return repo.findById(userTeamId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /user-teams?userId={userId} — returns all teams for a given user.
     * Always returns 200, with an empty list if the user has no teams.
     */
    @GetMapping(params = "userId")
    public List<SobUserTeam> getByUserId(@RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }
}
