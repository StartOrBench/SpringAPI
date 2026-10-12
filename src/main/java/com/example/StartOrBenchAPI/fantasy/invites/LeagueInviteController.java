package com.example.StartOrBenchAPI.fantasy.invites;

import com.example.StartOrBenchAPI.fantasy.invites.dto.AcceptInviteDto;
import com.example.StartOrBenchAPI.fantasy.invites.dto.CreateInviteDto;
import com.example.StartOrBenchAPI.fantasy.invites.dto.LeagueInviteDto;
import com.example.StartOrBenchAPI.fantasy.invites.dto.PendingInviteDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Handles HTTP requests for league invites. Commissioner actions live under a league
 * (/fantasy/leagues/{id}/invites); the invited user's own actions live under /fantasy/invites.
 */
@RestController
@RequestMapping("/fantasy")
public class LeagueInviteController {

    private static final String COMMISSIONER_OR_ADMIN = "hasRole('ADMIN') or "
            + "@fantasyLeagueRepository.isCommissioner(#leagueId, T(java.util.UUID).fromString(principal))";

    private final LeagueInviteService service;
    private final LeagueInviteRepository repo;

    public LeagueInviteController(LeagueInviteService service, LeagueInviteRepository repo) {
        this.service = service;
        this.repo = repo;
    }

    /**
     * POST /fantasy/leagues/{leagueId}/invites — commissioner (or ADMIN) invites an existing account by email.
     * 201 with the invite, 400 invalid / self-invite, 403 not the commissioner, 404 no such league or account,
     * 409 imported league, league full, already a member, or already invited.
     */
    @PreAuthorize(COMMISSIONER_OR_ADMIN)
    @PostMapping("/leagues/{leagueId}/invites")
    public ResponseEntity<LeagueInviteDto> invite(
            @AuthenticationPrincipal String principal,
            @PathVariable Long leagueId,
            @Valid @RequestBody CreateInviteDto request) {
        LeagueInviteDto invite = service.invite(leagueId, UUID.fromString(principal), request.email());
        return ResponseEntity.status(HttpStatus.CREATED).body(invite);
    }

    /** GET /fantasy/leagues/{leagueId}/invites — commissioner (or ADMIN) lists every invite for the league. */
    @PreAuthorize(COMMISSIONER_OR_ADMIN)
    @GetMapping("/leagues/{leagueId}/invites")
    public List<LeagueInviteDto> listForLeague(@PathVariable Long leagueId) {
        return repo.findByLeague(leagueId);
    }

    /** DELETE /fantasy/leagues/{leagueId}/invites/{inviteId} — commissioner (or ADMIN) revokes a pending invite. */
    @PreAuthorize(COMMISSIONER_OR_ADMIN)
    @DeleteMapping("/leagues/{leagueId}/invites/{inviteId}")
    public ResponseEntity<Void> revoke(
            @AuthenticationPrincipal String principal,
            @PathVariable Long leagueId,
            @PathVariable UUID inviteId) {
        service.revoke(leagueId, inviteId, UUID.fromString(principal));
        return ResponseEntity.noContent().build();
    }

    /** GET /fantasy/invites — the caller's own pending invites, newest first. */
    @GetMapping("/invites")
    public List<PendingInviteDto> myPendingInvites(@AuthenticationPrincipal String principal) {
        return repo.findPendingForUser(UUID.fromString(principal));
    }

    /**
     * POST /fantasy/invites/{inviteId}/accept — the invited user joins the league with a team of the given name.
     * 200 with the new team, 404 if the invite isn't theirs, 409 if no longer pending or the league is full.
     */
    @PostMapping("/invites/{inviteId}/accept")
    public TeamInfoDto accept(
            @AuthenticationPrincipal String principal,
            @PathVariable UUID inviteId,
            @Valid @RequestBody AcceptInviteDto request) {
        return service.accept(inviteId, UUID.fromString(principal), request.teamName());
    }

    /** POST /fantasy/invites/{inviteId}/decline — the invited user turns the invite down. 204, 404, or 409. */
    @PostMapping("/invites/{inviteId}/decline")
    public ResponseEntity<Void> decline(
            @AuthenticationPrincipal String principal,
            @PathVariable UUID inviteId) {
        service.decline(inviteId, UUID.fromString(principal));
        return ResponseEntity.noContent().build();
    }
}
