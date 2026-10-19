package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.fantasy.trades.dto.ProposeTradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeDto;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * Handles HTTP requests for trades. Anyone in a league can see its trades; proposing needs a team in the league;
 * accepting, declining, cancelling and undoing are limited to the right party (checked in TradeService).
 */
@RestController
@RequestMapping("/fantasy")
public class TradeController {

    private static final String MEMBER = "@teamInfoRepository.isLeagueMember(T(java.util.UUID).fromString(principal), #leagueId)";

    private final TradeService service;

    public TradeController(TradeService service) {
        this.service = service;
    }

    /**
     * POST /fantasy/leagues/{leagueId}/trades — offers a trade from your team in this league to recipientTeamId.
     * 201 with the trade; 400 bad offer; 403 no team in the league; 404 no league/recipient; 409 imported league or
     * draft in progress.
     */
    @PreAuthorize(MEMBER)
    @PostMapping("/leagues/{leagueId}/trades")
    public ResponseEntity<TradeDto> propose(
            Authentication authentication,
            @PathVariable Long leagueId,
            @Valid @RequestBody ProposeTradeDto request) {
        TradeDto trade = service.propose(leagueId, UUID.fromString(authentication.getName()), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(trade);
    }

    /**
     * GET /fantasy/leagues/{leagueId}/trades?status=&page=&size= — the league's trades, newest first. status is one of
     * PENDING, ACCEPTED, DECLINED, CANCELLED, REVERSED (default all); size default 25, max 100. League members and admins.
     */
    @PreAuthorize("hasRole('ADMIN') or " + MEMBER)
    @GetMapping("/leagues/{leagueId}/trades")
    public List<TradeDto> list(
            @PathVariable Long leagueId,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        return service.list(leagueId, status, page, size);
    }

    /** GET /fantasy/trades/{tradeId} — one trade with its items; 404 unless you're in its league. */
    @GetMapping("/trades/{tradeId}")
    public TradeDto get(Authentication authentication, @PathVariable UUID tradeId) {
        return service.get(tradeId, userId(authentication), isAdmin(authentication));
    }

    /** POST /fantasy/trades/{tradeId}/accept — the receiving team's owner accepts; the players move immediately. */
    @PostMapping("/trades/{tradeId}/accept")
    public TradeDto accept(Authentication authentication, @PathVariable UUID tradeId) {
        return service.accept(tradeId, userId(authentication), isAdmin(authentication));
    }

    /** POST /fantasy/trades/{tradeId}/decline — the receiving team's owner turns the offer down. */
    @PostMapping("/trades/{tradeId}/decline")
    public TradeDto decline(Authentication authentication, @PathVariable UUID tradeId) {
        return service.decline(tradeId, userId(authentication), isAdmin(authentication));
    }

    /** POST /fantasy/trades/{tradeId}/cancel — the proposing team's owner withdraws a pending offer. */
    @PostMapping("/trades/{tradeId}/cancel")
    public TradeDto cancel(Authentication authentication, @PathVariable UUID tradeId) {
        return service.cancel(tradeId, userId(authentication), isAdmin(authentication));
    }

    /** POST /fantasy/trades/{tradeId}/reverse — the commissioner (or an admin) undoes an accepted trade. */
    @PostMapping("/trades/{tradeId}/reverse")
    public TradeDto reverse(Authentication authentication, @PathVariable UUID tradeId) {
        return service.reverse(tradeId, userId(authentication), isAdmin(authentication));
    }

    private static UUID userId(Authentication authentication) {
        return UUID.fromString(authentication.getName());
    }

    private static boolean isAdmin(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }
}
