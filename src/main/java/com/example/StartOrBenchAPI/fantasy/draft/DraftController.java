package com.example.StartOrBenchAPI.fantasy.draft;

import com.example.StartOrBenchAPI.fantasy.draft.dto.AvailablePlayerDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.CreateDraftDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftOrderEntryDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftPickDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftStateDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.MakePickDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.SetDraftOrderDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Handles HTTP requests for a native league's draft. Setup (create, order, start) is for the commissioner;
 * any member can watch the draft and the available players; picks are checked against whose turn it is.
 */
@RestController
@RequestMapping("/fantasy/leagues/{leagueId}/draft")
public class DraftController {

    private static final String COMMISSIONER_OR_ADMIN = "hasRole('ADMIN') or "
            + "@fantasyLeagueRepository.isCommissioner(#leagueId, T(java.util.UUID).fromString(principal))";
    private static final String MEMBER_OR_ADMIN = "hasRole('ADMIN') or "
            + "@teamInfoRepository.isLeagueMember(T(java.util.UUID).fromString(principal), #leagueId)";

    private final DraftService service;

    public DraftController(DraftService service) {
        this.service = service;
    }

    /**
     * POST /fantasy/leagues/{leagueId}/draft — creates the draft (SNAKE or LINEAR), one round per roster spot.
     * 201, 403 not the commissioner, 404 no league, 409 imported league or draft already exists.
     */
    @PreAuthorize(COMMISSIONER_OR_ADMIN)
    @PostMapping
    public ResponseEntity<DraftDto> create(@PathVariable Long leagueId, @Valid @RequestBody CreateDraftDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.createDraft(leagueId, request));
    }

    /** DELETE /fantasy/leagues/{leagueId}/draft — removes a draft that hasn't started. 204, 404, or 409 once started. */
    @PreAuthorize(COMMISSIONER_OR_ADMIN)
    @DeleteMapping
    public ResponseEntity<Void> delete(@PathVariable Long leagueId) {
        service.deleteDraft(leagueId);
        return ResponseEntity.noContent().build();
    }

    /** PUT /fantasy/leagues/{leagueId}/draft/order — sets the first-round order from a list of every team id. */
    @PreAuthorize(COMMISSIONER_OR_ADMIN)
    @PutMapping("/order")
    public List<DraftOrderEntryDto> setOrder(@PathVariable Long leagueId, @Valid @RequestBody SetDraftOrderDto request) {
        return service.setOrder(leagueId, request.teamIds());
    }

    /** POST /fantasy/leagues/{leagueId}/draft/order/randomize — sets a random first-round order. */
    @PreAuthorize(COMMISSIONER_OR_ADMIN)
    @PostMapping("/order/randomize")
    public List<DraftOrderEntryDto> randomizeOrder(@PathVariable Long leagueId) {
        return service.randomizeOrder(leagueId);
    }

    /** POST /fantasy/leagues/{leagueId}/draft/start — starts the draft. 404 no draft; 409 league not full / no order / started. */
    @PreAuthorize(COMMISSIONER_OR_ADMIN)
    @PostMapping("/start")
    public DraftDto start(@AuthenticationPrincipal String principal, @PathVariable Long leagueId) {
        return service.startDraft(leagueId, UUID.fromString(principal));
    }

    /**
     * GET /fantasy/leagues/{leagueId}/draft?afterPick={n} — the draft's status, pick order, the pick on the
     * clock and the made picks after pick n (default 0 = all). Poll with the highest pick number you have.
     */
    @PreAuthorize(MEMBER_OR_ADMIN)
    @GetMapping
    public DraftStateDto state(@PathVariable Long leagueId, @RequestParam(defaultValue = "0") int afterPick) {
        return service.getState(leagueId, afterPick);
    }

    /**
     * GET /fantasy/leagues/{leagueId}/draft/available?position=&page=&size= — players and defenses still
     * available, best first by last season's fantasy points. position: QB, RB, WR, TE, K or DEF (default all);
     * size default 25, max 100.
     */
    @PreAuthorize(MEMBER_OR_ADMIN)
    @GetMapping("/available")
    public List<AvailablePlayerDto> available(
            @PathVariable Long leagueId,
            @RequestParam(required = false) String position,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return service.available(leagueId, position, page, size);
    }

    /**
     * POST /fantasy/leagues/{leagueId}/draft/picks — makes the pick on the clock with exactly one of playerId /
     * defId. 200 with the pick; 403 if it isn't your pick (the commissioner may pick for anyone); 409 if the
     * draft isn't in progress or the player is taken.
     */
    @PreAuthorize(MEMBER_OR_ADMIN)
    @PostMapping("/picks")
    public DraftPickDto pick(Authentication authentication, @PathVariable Long leagueId, @RequestBody MakePickDto request) {
        boolean admin = authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
        return service.makePick(leagueId, UUID.fromString(authentication.getName()), admin, request);
    }
}
