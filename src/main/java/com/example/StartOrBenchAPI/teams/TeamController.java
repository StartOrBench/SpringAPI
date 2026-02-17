package com.example.StartOrBenchAPI.teams;

import com.example.StartOrBenchAPI.teams.dto.TeamDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/teams")
public class TeamController {

    private final TeamRepository repo;

    public TeamController(TeamRepository repo) {
        this.repo = repo;
    }


    @GetMapping("/{id}")
    public ResponseEntity<TeamDto> getById(@PathVariable UUID id) {
        return repo.findById(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }
}
