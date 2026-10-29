package com.example.StartOrBenchAPI.fantasy.schedule;

import com.example.StartOrBenchAPI.fantasy.schedule.dto.MatchupUpdateDto;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.SchedulePairingDto;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Handles the Python pipeline's writes for imported leagues' schedules (fantasy_matchups.py). SERVICE role only,
 * enforced in SecurityConfig; no user principal is read. Members read the games through GET
 * /fantasy/leagues/{leagueId}/matchups.
 */
@RestController
@RequestMapping("/fantasy/schedule")
public class ImportedScheduleController {
    private final ImportedScheduleService service;

    public ImportedScheduleController(ImportedScheduleService service) {
        this.service = service;
    }

    /**
     * POST /fantasy/schedule/batch — replaces the pairings of every league week named in the batch.
     * Returns the number of games inserted; 400 for an empty list, a native or unknown league, or a bad pairing.
     */
    @PostMapping("/batch")
    public ResponseEntity<Integer> postPairingsBatch(@RequestBody @NotEmpty List<@Valid SchedulePairingDto> rows) {
        try {
            return ResponseEntity.ok(service.replacePairings(rows));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }

    /**
     * PUT /fantasy/schedule/matchups/batch — sets points, projected totals and/or results of stored games.
     * Returns the number of games updated (a native league's or unknown matchup isn't); 400 for an empty list or row.
     */
    @PutMapping("/matchups/batch")
    public ResponseEntity<Integer> putMatchupsBatch(@RequestBody @NotEmpty List<@Valid MatchupUpdateDto> rows) {
        try {
            return ResponseEntity.ok(service.updateMatchups(rows));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
