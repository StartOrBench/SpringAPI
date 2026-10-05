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

    public NflScoresController(NflScoresService service) {
        this.service = service;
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
}
