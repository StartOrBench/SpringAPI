package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.UpdateLeagueDto;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/** Handles HTTP requests for fantasy league data. */
@RestController
@RequestMapping("/fantasy/leagues")
public class FantasyLeagueController {

    private final FantasyLeagueRepository repo;
    private final LeagueService service;
    public FantasyLeagueController(FantasyLeagueRepository repo, LeagueService service) {
        this.repo = repo;
        this.service = service;
    }

    /** GET /fantasy/leagues/{leagueId} — returns the league, or 404 if not found. */
    @GetMapping("/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> getById(@PathVariable Long leagueId) {
        return repo.findById(leagueId)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    // Create New League
    @PostMapping("/create")
    public ResponseEntity<FantasyLeagueDto> createNewFantasyLeague(
            @AuthenticationPrincipal String commissionerId,
            @Valid @RequestBody CreateLeagueDto request){

        UUID commissionerUUID = UUID.fromString(commissionerId);

        return service.createNewLeague(commissionerUUID, request)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.internalServerError().build());
    }

    /**
     * PUT /fantasy/leagues/update/{leagueId} — commissioner (or ADMIN) edits name, size, visibility,
     * join policy and/or the roster+scoring presets. Omitted fields are unchanged.
     * 200 with the updated league, 400 invalid, 403 not the commissioner, 404 no such league, 409 not editable now.
     */
    @PreAuthorize("hasRole('ADMIN') or "
            + "@fantasyLeagueRepository.isCommissioner(#leagueId, T(java.util.UUID).fromString(principal))")
    @PutMapping("/update/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> updateFantasyLeague(
            @PathVariable Long leagueId,
            @Valid @RequestBody UpdateLeagueDto request) {
        return ResponseEntity.ok(service.updateLeague(leagueId, request));
    }

    // invite player to League
    // this must go through service layer and send out responses to all players on league for approval ( if flagged in rules )
    @PutMapping("/invite/{leagueId}")
    public ResponseEntity<FantasyLeagueDto> invitePlayerToLeague(@PathVariable Integer leagueId, @RequestBody String newUserEmail){
        //TODO
        return null;
    }

    /**
     * DELETE /fantasy/leagues/{leagueId} — deletes the league and everything scoped to it (teams,
     * rosters, schedule, matchups). Allowed for ADMIN and the commissioner of a native league; an
     * imported league has no commissioner, so any user with a team in it may delete it.
     * 204 on success, 403 not allowed, 404 no such league.
     */
    @PreAuthorize("hasRole('ADMIN') or "
            + "@fantasyLeagueRepository.canDeleteLeague(#leagueId, T(java.util.UUID).fromString(principal))")
    @DeleteMapping("/{leagueId}")
    public ResponseEntity<Void> deleteFantasyLeague(@PathVariable Long leagueId) {
        service.deleteLeague(leagueId);
        return ResponseEntity.noContent().build();
    }
}
