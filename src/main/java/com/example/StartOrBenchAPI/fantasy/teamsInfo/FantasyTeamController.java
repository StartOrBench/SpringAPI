package com.example.StartOrBenchAPI.fantasy.teamsInfo;

import com.example.StartOrBenchAPI.fantasy.teamsInfo.dto.FantasyTeamInfoDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/fantasy/teams")
public class FantasyTeamController {
    private final FantasyTeamRepository repo;

    public FantasyTeamController(FantasyTeamRepository repo) {
        this.repo = repo;
    }

    @GetMapping("/{userTeamId}")
    public ResponseEntity<FantasyTeamInfoDto> getById(@PathVariable UUID userTeamId) {
        return repo.findById(userTeamId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    @GetMapping(params = "userId")
    public List<FantasyTeamInfoDto> getByUserId(@RequestParam UUID userId) {
        return repo.findByUserId(userId);
    }
}
