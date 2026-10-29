package com.example.StartOrBenchAPI.nflscores;

import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Handles HTTP requests for the live NFL scoreboard. */
@RestController
@RequestMapping("/nfl/scoreboard")
public class NflScoresController {
    private final NflScoresService service;
    private final NflScoresRepository repo;

    public NflScoresController(NflScoresService service, NflScoresRepository repo) {
        this.service = service;
        this.repo = repo;
    }

    /** POST /nfl/scoreboard/batch — upserts live game state and scores from the live-stats pipeline.
     * Body is a bare JSON array of games. Returns the number of rows written (stale polls are skipped), or 400
     * if the list is empty or a game is invalid. Restricted to the SERVICE role in SecurityConfig — only the
     * Python pipeline writes these.
     */
    @PostMapping("/batch")
    public ResponseEntity<Integer> postScoreboardBatch(
            @RequestBody @NotEmpty List<@Valid NflScoresDto> games)
    {
        try
        {
            return ResponseEntity.ok(service.upsertScoreboard(games));
        }
        catch (DataIntegrityViolationException e)
        {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * GET /nfl/scoreboard/today — today's games (scores, clock, status), plus any still in
     * progress, for the live ticker. 204 if there are none.
     */
    @GetMapping("/today")
    public ResponseEntity<List<NflScoresDto>> getToday() {
        List<NflScoresDto> games = repo.findToday();

        if (games.isEmpty())
        {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(games);
    }

    /**
     * GET /nfl/scoreboard/{season}/{week} — every game stored for that season/week (same shape as /today), ordered by
     * kickoff, or 204 if the scoreboard holds none (the live job only stores weeks it has polled).
     */
    @GetMapping("/{season}/{week}")
    public ResponseEntity<List<NflScoresDto>> getByWeek(@PathVariable int season, @PathVariable int week) {
        List<NflScoresDto> games = repo.findByWeek(season, week);
        if (games.isEmpty())
        {
            return ResponseEntity.noContent().build();
        }
        return ResponseEntity.ok(games);
    }
}
