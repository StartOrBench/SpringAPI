package com.example.StartOrBenchAPI.stats.projections;

import com.example.StartOrBenchAPI.stats.projections.dto.PlayerProjectionUpsertDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Handles writes from the Python stats/ML service: next week's predictions and, later, the
 * actual outcome for a past week (for model evaluation). Restricted to the SERVICE role in
 * SecurityConfig — not USER, not ADMIN.
 */
@RestController
@RequestMapping("/stats/projections")
public class NflPlayerProjectionController {
    private final NflPlayerProjectionService service;

    public NflPlayerProjectionController(NflPlayerProjectionService service) {
        this.service = service;
    }

    /**
     * PUT /stats/projections/batch — upserts a batch of per-player projections/actuals.
     * Returns the number of rows upserted, or 400 if the list is empty or a row sets neither
     * projPoints nor actualPoints.
     */
    @PutMapping("/batch")
    public ResponseEntity<Integer> putProjectionsBatch(
            @RequestBody @NotEmpty List<@Valid PlayerProjectionUpsertDto> rows) {
        try {
            return ResponseEntity.ok(service.upsertProjections(rows));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
