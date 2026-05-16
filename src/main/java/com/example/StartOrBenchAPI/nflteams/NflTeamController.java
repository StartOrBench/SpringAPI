package com.example.StartOrBenchAPI.nflteams;

import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import com.example.StartOrBenchAPI.nflplayers.enums.NflPosition;
import com.example.StartOrBenchAPI.nflteams.dto.NflTeamDto;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Handles HTTP requests for NFL team data.
 */
@RestController
@RequestMapping("/teams")
public class NflTeamController {

    private final NflTeamRepository repo;

    public NflTeamController(NflTeamRepository repo) {
        this.repo = repo;
    }

    /**
     * GET /teams/{teamKey} — returns the team, or 404 if not found.
     * {@code teamKey} is uppercased before lookup (e.g. "kc" → "KC").
     */
    @GetMapping("/{teamKey}")
    public ResponseEntity<NflTeamDto> getByTeamKey(@PathVariable String teamKey) {

        return repo.findByTeamKey(teamKey.toUpperCase())
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * GET /teams/{teamKey}/roster — returns all players on the team's roster, or 204 if none found.
     */
    @GetMapping("/{teamKey}/roster")
    public ResponseEntity<List<NflPlayerSummaryDto>> getNflRosterByTeamKey(@PathVariable String teamKey){
        try {
            List<NflPlayerSummaryDto> players = repo.getNflRosterStatsSummary(teamKey);

            if (players.isEmpty()) {
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.ok(players);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        } catch (DataAccessException e) {
            return ResponseEntity.internalServerError().build(); // 500 error
        }
    }

    /**
     * GET /teams/{teamKey}/{position} — returns all players at the given position on the team's roster.
     */
    @GetMapping("/{teamKey}/{position}")
    public ResponseEntity<List<NflPlayerSummaryDto>> getNflPositionRoster(@PathVariable String teamKey, @PathVariable String position){
        try {
            NflPosition pos = NflPosition.valueOf(position.toUpperCase());

            List<NflPlayerSummaryDto> players = repo.getNflRosterPositionStatsSummary(teamKey, pos);

            if (players.isEmpty()) {
                return ResponseEntity.noContent().build();
            }
            return ResponseEntity.ok(players);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        } catch (DataAccessException e) {
            return ResponseEntity.internalServerError().build(); // 500 error
        }
    }
}
