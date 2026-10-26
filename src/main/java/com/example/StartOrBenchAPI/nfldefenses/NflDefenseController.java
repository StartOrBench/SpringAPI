package com.example.StartOrBenchAPI.nfldefenses;

import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseFantasyStatsDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseWeeklyStatsDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Handles HTTP requests for NFL team defenses (the D/ST a fantasy roster holds). Defenses are not
 * player rows, so they aren't reachable through /players or NflPosition.
 */
@RestController
@RequestMapping("/defenses")
public class NflDefenseController {

    private final NflDefenseRepository repo;

    public NflDefenseController(NflDefenseRepository repo) {
        this.repo = repo;
    }

    /** GET /defenses — every team defense ordered by team name, or 204 if there are none. */
    @GetMapping
    public ResponseEntity<List<NflDefenseDto>> getAll() {
        List<NflDefenseDto> defenses = repo.findAll();
        if (defenses.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(defenses);
    }

    /** GET /defenses/{teamAbbr} — the defense for a team (e.g. "kc" or "KC"), or 404. */
    @GetMapping("/{teamAbbr}")
    public ResponseEntity<NflDefenseDto> getByTeamAbbr(@PathVariable String teamAbbr) {
        return repo.findByTeamAbbr(teamAbbr.toUpperCase())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /defenses/{teamAbbr}/weekly/{season}/{week} — the defense's raw regular-season stats for that
     * week (sacks, interceptions, fumble recoveries, defensive TDs, safeties, blocks...), or 404 if the
     * team has no stats for it. Points and yards allowed aren't included.
     */
    @GetMapping("/{teamAbbr}/weekly/{season}/{week}")
    public ResponseEntity<NflDefenseWeeklyStatsDto> getWeeklyStats(
            @PathVariable String teamAbbr, @PathVariable int season, @PathVariable int week) {
        return repo.findWeeklyStats(teamAbbr.toUpperCase(), season, week)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /defenses/{teamAbbr}/fantasy/{season}/{week} — the defense's fantasy D/ST line from Sleeper (points and
     * yards allowed, its stat line, fantasyPointsPpr), or 404 if there's none yet. Written only by the live job, 2026 on.
     */
    @GetMapping("/{teamAbbr}/fantasy/{season}/{week}")
    public ResponseEntity<NflDefenseFantasyStatsDto> getFantasyStats(
            @PathVariable String teamAbbr, @PathVariable int season, @PathVariable int week) {
        return repo.findFantasyStats(teamAbbr.toUpperCase(), season, week)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /defenses/fantasy/{season}/{week} — every defense's fantasy D/ST line (Sleeper) for one
     * week, for the live ticker's point sum. 204 if there are none yet.
     */
    @GetMapping("/fantasy/{season}/{week}")
    public ResponseEntity<List<NflDefenseFantasyStatsDto>> getAllFantasyStats(
            @PathVariable int season, @PathVariable int week) {
        List<NflDefenseFantasyStatsDto> stats = repo.findAllFantasyStats(season, week);
        if (stats.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(stats);
    }
}
