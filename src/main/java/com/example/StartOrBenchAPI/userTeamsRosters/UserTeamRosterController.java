package com.example.StartOrBenchAPI.userTeamsRosters;

import com.example.StartOrBenchAPI.userTeamsRosters.dto.UserTeamRoster;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/rosters")
public class UserTeamRosterController {
    private final UserTeamRosterRepository repo;

    public UserTeamRosterController(UserTeamRosterRepository repo) {
        this.repo = repo;
    }

    /**
     * GET /rosters/{id} — returns a single roster entry, or 404 if not found.
     */
    @GetMapping("/{id}")
    public ResponseEntity<UserTeamRoster> getById(@PathVariable int id) {
        return repo.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /rosters?rosterId={rosterId} — returns all entries for a given team.
     * Always returns 200, with an empty list if the team has no roster entries.
     */
    @GetMapping(params = "rosterId")
    public List<UserTeamRoster> getByRosterId(@RequestParam UUID rosterId) {
        return repo.findByRosterId(rosterId);
    }

    /**
     * GET /rosters?userId={userId} — returns all roster entries across every team for a given user.
     * Always returns 200, with an empty list if the user has no roster entries.
     */
    @GetMapping(params = "userId")
    public List<UserTeamRoster> getByUserId(@RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }
}
