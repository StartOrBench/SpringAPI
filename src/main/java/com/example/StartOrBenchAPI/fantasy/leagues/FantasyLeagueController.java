package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.JoinCodeDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.JoinLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.UpdateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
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

    /**
     * POST /fantasy/leagues/{leagueId}/join-code — commissioner (or ADMIN) generates or rotates the
     * league's shareable invite code. 200 with the new code, 403 not the commissioner, 404 no such
     * league, 409 imported league.
     */
    @PreAuthorize("hasRole('ADMIN') or "
            + "@fantasyLeagueRepository.isCommissioner(#leagueId, T(java.util.UUID).fromString(principal))")
    @PostMapping("/{leagueId}/join-code")
    public ResponseEntity<JoinCodeDto> createJoinCode(@PathVariable Long leagueId) {
        return ResponseEntity.ok(service.createOrRotateJoinCode(leagueId));
    }

    /**
     * GET /fantasy/leagues/{leagueId}/join-code — commissioner (or ADMIN) views the current code
     * (null if none is set). 403 not the commissioner, 404 no such league.
     */
    @PreAuthorize("hasRole('ADMIN') or "
            + "@fantasyLeagueRepository.isCommissioner(#leagueId, T(java.util.UUID).fromString(principal))")
    @GetMapping("/{leagueId}/join-code")
    public ResponseEntity<JoinCodeDto> getJoinCode(@PathVariable Long leagueId) {
        return ResponseEntity.ok(service.getJoinCode(leagueId));
    }

    /**
     * DELETE /fantasy/leagues/{leagueId}/join-code — commissioner (or ADMIN) disables the invite
     * code. 204, 403 not the commissioner, 404 no such league.
     */
    @PreAuthorize("hasRole('ADMIN') or "
            + "@fantasyLeagueRepository.isCommissioner(#leagueId, T(java.util.UUID).fromString(principal))")
    @DeleteMapping("/{leagueId}/join-code")
    public ResponseEntity<Void> clearJoinCode(@PathVariable Long leagueId) {
        service.clearJoinCode(leagueId);
        return ResponseEntity.noContent().build();
    }

    /**
     * POST /fantasy/leagues/join — any signed-in user joins the league for this invite code,
     * creating a team with the given name immediately (no commissioner approval step). 200 with
     * the new team, 404 unknown code, 409 draft started, already a member, or the league is full.
     */
    @PostMapping("/join")
    public TeamInfoDto joinByCode(
            @AuthenticationPrincipal String principal,
            @Valid @RequestBody JoinLeagueDto request) {
        return service.joinByCode(UUID.fromString(principal), request.code(), request.teamName());
    }
}
