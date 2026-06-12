package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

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

    /** GET /fantasy/rosters?userId={userId} — returns all roster entries belonging to the given user. */
    @GetMapping(params = "userId")
    public List<FantasyRosterDto> getByUserId(@RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }
}
