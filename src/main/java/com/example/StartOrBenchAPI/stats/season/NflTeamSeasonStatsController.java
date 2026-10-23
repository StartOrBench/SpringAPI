package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.stats.season.dto.NflTeamSeasonStatsDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Handles HTTP requests for NFL season team stats (writes only for now). */
@RestController
@RequestMapping("/stats/season/team")
public class NflTeamSeasonStatsController {
    private final NflTeamSeasonStatsService service;

    public NflTeamSeasonStatsController(NflTeamSeasonStatsService service) {
        this.service = service;
    }

    /** POST /stats/season/team/final/batch — upserts final season team rows from the nightly stats job. Body is a bare JSON
     * array (snake_case keys). Returns the number of rows written, or 400 if the list is empty, a row is missing
     * a key, or a team doesn't exist. SERVICE role only (SecurityConfig).
     */
    @PostMapping("/final/batch")
    public ResponseEntity<Integer> postFinalStatsBatch(@RequestBody @NotEmpty List<@Valid NflTeamSeasonStatsDto> rows) {
        try {
            return ResponseEntity.ok(service.upsertStats(rows));
        } catch (DataIntegrityViolationException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
