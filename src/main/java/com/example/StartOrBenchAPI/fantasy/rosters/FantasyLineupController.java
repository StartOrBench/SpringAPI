package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.SetLineupDto;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Handles HTTP requests for setting a fantasy team's lineup (who starts and who sits). */
@RestController
@RequestMapping("/fantasy/rosters")
public class FantasyLineupController {

    private final FantasyLineupService service;

    public FantasyLineupController(FantasyLineupService service) {
        this.service = service;
    }

    /**
     * PUT /fantasy/rosters/{teamId}/lineup — sets the team's starters. The body lists the full set of starters
     * (playerIds for QB/RB/WR/TE/K, defIds for team defenses); everyone else on the roster goes to the bench, and
     * an empty body benches everyone. Replaces the previous lineup, so sending the same body twice is harmless.
     * <p>
     * Only the team's own owner (or an ADMIN) may do this — not the commissioner or other league members.
     * No game-time lock yet: the lineup can change at any time.
     *
     * @return 200 with the team's roster, starters first; 400 if a player isn't on the roster or the starters don't
     * fit the league's slots; 403 if not the team's owner; 404 no such team; 409 imported league
     */
    @PreAuthorize("hasRole('ADMIN') or "
            + "@teamInfoRepository.isTeamOwner(T(java.util.UUID).fromString(principal), #teamId)")
    @PutMapping("/{teamId}/lineup")
    public List<RosterPlayerDto> setLineup(@PathVariable UUID teamId, @RequestBody SetLineupDto request) {
        return service.setLineup(teamId, request);
    }
}
