package com.example.StartOrBenchAPI.fantasy.events;

import com.example.StartOrBenchAPI.fantasy.events.dto.LeagueEventDto;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/** Handles HTTP requests for a league's history. */
@RestController
@RequestMapping("/fantasy/leagues")
public class LeagueEventController {

    private final LeagueEventRepository repo;
    private final FantasyLeagueRepository leagueRepo;

    public LeagueEventController(LeagueEventRepository repo, FantasyLeagueRepository leagueRepo) {
        this.repo = repo;
        this.leagueRepo = leagueRepo;
    }

    /**
     * GET /fantasy/leagues/{leagueId}/history?page={page}&size={size}
     * Newest-first history of the league's major events. Any member of the league (or an ADMIN)
     * may read it; events flagged commissioner-only (declined / revoked invites) are included only
     * for the commissioner and ADMINs.
     *
     * @param page zero-indexed page (default 0)
     * @param size results per page (default 25, max 100)
     * @return 200 with the page (empty if no events), 400 if page/size is out of range, 403 if not a member
     */
    @PreAuthorize("hasRole('ADMIN') or "
            + "@teamInfoRepository.isLeagueMember(T(java.util.UUID).fromString(principal), #leagueId)")
    @GetMapping("/{leagueId}/history")
    public ResponseEntity<List<LeagueEventDto>> history(
            Authentication authentication,
            @PathVariable Long leagueId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        try {
            boolean admin = authentication.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
            boolean includeRestricted = admin
                    || leagueRepo.isCommissioner(leagueId, UUID.fromString(authentication.getName()));

            return ResponseEntity.ok(repo.findByLeague(leagueId, includeRestricted, page, size));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().build();
        }
    }
}
