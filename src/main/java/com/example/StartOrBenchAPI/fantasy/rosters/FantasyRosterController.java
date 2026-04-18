package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/fantasy/rosters")
public class FantasyRosterController {
    private final FantasyRosterRepository repo;

    public FantasyRosterController(FantasyRosterRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/{id}")
    public ResponseEntity<FantasyRosterDto> getById(@PathVariable int id) {
        return repo.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping(params = "rosterId")
    public List<FantasyRosterDto> getByRosterId(@RequestParam UUID rosterId) {
        return repo.findByRosterId(rosterId);
    }

    @GetMapping(params = "userId")
    public List<FantasyRosterDto> getByUserId(@RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }
}
