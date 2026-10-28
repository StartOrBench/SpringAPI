package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.fantasy.season.dto.MatchupsDto;
import com.example.StartOrBenchAPI.fantasy.season.dto.SeasonDto;
import com.example.StartOrBenchAPI.fantasy.season.dto.StandingDto;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/**
 * Handles HTTP requests for a native league's season: matchups and standings for members, and the retry that
 * starts the season if schedule generation failed after the draft. SERVICE tokens are denied: the role check comes
 * first so their non-UUID principal is never parsed.
 */
@RestController
@RequestMapping("/fantasy/leagues/{leagueId}")
public class SeasonController {

    private static final String MEMBER_OR_ADMIN = "hasRole('ADMIN') or (hasRole('USER') and "
            + "@teamInfoRepository.isLeagueMember(T(java.util.UUID).fromString(principal), #leagueId))";
    private static final String COMMISSIONER_OR_ADMIN = "hasRole('ADMIN') or (hasRole('USER') and "
            + "@fantasyLeagueRepository.isCommissioner(#leagueId, T(java.util.UUID).fromString(principal)))";

    private final SeasonService seasonService;
    private final ScheduleService scheduleService;

    public SeasonController(SeasonService seasonService, ScheduleService scheduleService) {
        this.seasonService = seasonService;
        this.scheduleService = scheduleService;
    }

    /**
     * GET /fantasy/leagues/{leagueId}/matchups?week= — the games of a week (default: the current week).
     * 403 not a member, 404 not a native league, 400 week outside the schedule.
     */
    @PreAuthorize(MEMBER_OR_ADMIN)
    @GetMapping("/matchups")
    public MatchupsDto matchups(@PathVariable Long leagueId, @RequestParam(required = false) Integer week) {
        return seasonService.matchups(leagueId, week);
    }

    /** GET /fantasy/leagues/{leagueId}/standings — teams ranked by record, then points scored. 403, 404. */
    @PreAuthorize(MEMBER_OR_ADMIN)
    @GetMapping("/standings")
    public List<StandingDto> standings(@PathVariable Long leagueId) {
        return seasonService.standings(leagueId);
    }

    /**
     * POST /fantasy/leagues/{leagueId}/season/generate — starts the season of a league whose draft is complete.
     * Retry for a failed automatic start; safe to repeat. 403 not the commissioner, 404, 409 draft not complete.
     */
    @PreAuthorize(COMMISSIONER_OR_ADMIN)
    @PostMapping("/season/generate")
    public SeasonDto generate(@AuthenticationPrincipal String principal, @PathVariable Long leagueId) {
        return scheduleService.generate(leagueId, UUID.fromString(principal));
    }
}
