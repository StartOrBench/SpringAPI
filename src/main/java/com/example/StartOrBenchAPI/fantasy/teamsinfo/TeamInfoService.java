package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamStandingsDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class TeamInfoService {
    private final TeamInfoRepository repo;

    public TeamInfoService(TeamInfoRepository repo)
    {
        this.repo = repo;
    }

    /** Upserts the weekly standings batch all-or-nothing, so one bad row can't half-update a league. */
    @Transactional
    public int updateLeagueStandings(List<TeamStandingsDto> teams)
    {
        return repo.upsertLeagueStandings(teams);
    }
}
