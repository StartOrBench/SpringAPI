package com.example.StartOrBenchAPI.nfldefenses;

import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseLiveStatsDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Handles writes of fantasy D/ST stats from the live job. */
@RestController
@RequestMapping("/stats/weekly/defense")
public class NflDefenseStatsController {
    private final NflDefenseService service;

    public NflDefenseStatsController(NflDefenseService service) {
        this.service = service;
    }

    /** POST /stats/weekly/defense/live/batch — upserts D/ST rows from the game-day job (full overwrite; its poll after
     * a game ends stores the final line). Body is a bare JSON array (snake_case keys). Returns the number of rows
     * written, or 400 if the list is empty, a row is missing a key, or a defense doesn't exist. SERVICE role only.
     */
    @PostMapping("/live/batch")
    public ResponseEntity<Integer> postLiveStatsBatch(@RequestBody @NotEmpty List<@Valid NflDefenseLiveStatsDto> rows) {
        try {
            return ResponseEntity.ok(service.upsertLiveStats(rows));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
