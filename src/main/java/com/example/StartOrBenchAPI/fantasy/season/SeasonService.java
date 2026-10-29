package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.fantasy.season.dto.MatchupsDto;
import com.example.StartOrBenchAPI.fantasy.season.dto.StandingDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

/**
 * Reads of a league's season: the games of a week (any league; imported ones are written by the pipeline) and the
 * standings (native leagues only). Caller authorization (league member / ADMIN) happens in the controller. Throws
 * ResponseStatusException: 404 no league / standings of an imported league, 400 week out of range.
 */
@Service
public class SeasonService {
    private final SeasonRepository seasonRepo;

    public SeasonService(SeasonRepository seasonRepo) {
        this.seasonRepo = seasonRepo;
    }

    /**
     * The games of one week; week defaults to the league's current week. A league with no schedule yet returns an
     * empty list. 400 if the week isn't one of the scheduled weeks.
     */
    @Transactional(readOnly = true)
    public MatchupsDto matchups(Long leagueId, Integer week) {
        SeasonLeague league = requireLeague(leagueId);
        Optional<int[]> bounds = seasonRepo.scheduleBounds(leagueId, league.season());
        if (bounds.isEmpty()) {
            return new MatchupsDto(leagueId, week != null ? week : league.currentWeek(), List.of());
        }

        int target = week != null ? week : league.currentWeek() != null ? league.currentWeek() : bounds.get()[0];
        if (target < bounds.get()[0] || target > bounds.get()[1]) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Week must be between " + bounds.get()[0] + " and " + bounds.get()[1]);
        }
        return new MatchupsDto(leagueId, target, seasonRepo.findMatchups(leagueId, league.season(), target));
    }

    /** The league's teams ranked by record, then points scored. All zeros before the first week is settled. */
    @Transactional(readOnly = true)
    public List<StandingDto> standings(Long leagueId) {
        requireNative(leagueId);
        return seasonRepo.findStandings(leagueId);
    }

    private SeasonLeague requireLeague(Long leagueId) {
        return seasonRepo.findLeague(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));
    }

    private SeasonLeague requireNative(Long leagueId) {
        SeasonLeague league = requireLeague(leagueId);
        if (!"SOB".equals(league.provider())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found");
        }
        return league;
    }
}
