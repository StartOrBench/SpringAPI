package com.example.StartOrBenchAPI.mlservice;

import com.example.StartOrBenchAPI.mlservice.dto.MlRecentWeeklyStatsDto;
import com.example.StartOrBenchAPI.nflplayers.enums.NflPosition;
import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * ML SERVICE ONLY. Reads for the Python stats/ML service, never for the Web app or users: every route here lives under
 * {@code /ml-service} and SecurityConfig restricts that prefix to the SERVICE role (a USER or ADMIN token gets 403).
 * Do not add Web/user routes here, and do not add ML routes to the Web/user controllers.
 */
@RestController
@RequestMapping("/ml-service")
public class MlServiceController {
    private static final int MAX_RECENT_WEEKS = 8;

    private final MlServiceRepository repo;

    public MlServiceController(MlServiceRepository repo) {
        this.repo = repo;
    }

    /**
     * GET /ml-service/stats/weekly/{season}/recent?beforeWeek={w}&weeks={n}&position={pos} — every finalized REG weekly
     * row of the season for weeks [max(1, w - n), w - 1], with position and fullName joined in, for building rolling
     * features. {@code position} is optional (case-insensitive; all positions when omitted). Defaults: weeks=5, at
     * most 8; beforeWeek has no upper bound. Returns 200 with the rows, 204 if none (e.g. beforeWeek=1), or 400 if
     * beforeWeek is missing or below 1, weeks is outside 1..8, or the position is unknown.
     */
    @GetMapping("/stats/weekly/{season}/recent")
    public ResponseEntity<List<MlRecentWeeklyStatsDto>> recentWeeklyStats(
            @PathVariable int season,
            @RequestParam int beforeWeek,
            @RequestParam(defaultValue = "5") int weeks,
            @RequestParam(required = false) String position
    ) {
        if (beforeWeek < 1 || weeks < 1 || weeks > MAX_RECENT_WEEKS) {
            return ResponseEntity.badRequest().build();
        }
        String pos;
        try {
            pos = position == null ? null : NflPosition.valueOf(position.toUpperCase()).name();
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
        List<MlRecentWeeklyStatsDto> rows = repo.findRecentWeeklyStats(season, Math.max(1, beforeWeek - weeks), beforeWeek - 1, pos);
        if (rows.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(rows);
    }

    /**
     * GET /ml-service/scoreboard/{season}/{week} — every stored game for that season/week (same shape as
     * /nfl/scoreboard/today), ordered by kickoff, or 204 if the scoreboard holds none (the live job only stores weeks
     * it has polled, so a future week may be absent).
     */
    @GetMapping("/scoreboard/{season}/{week}")
    public ResponseEntity<List<NflScoresDto>> scoreboardByWeek(@PathVariable int season, @PathVariable int week) {
        List<NflScoresDto> games = repo.findScoreboardByWeek(season, week);
        if (games.isEmpty()) {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(games);
    }
}
