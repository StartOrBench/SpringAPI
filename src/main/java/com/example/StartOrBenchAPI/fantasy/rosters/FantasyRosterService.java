package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterUpdateDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class FantasyRosterService {
    private final FantasyRosterRepository repo;

    public FantasyRosterService(FantasyRosterRepository repo)
    {
        this.repo = repo;
    }

    /** Replaces every roster in the daily batch all-or-nothing, so one bad row can't leave a roster empty. */
    @Transactional
    public int replaceFantasyRosters(List<RosterUpdateDto> rows)
    {
        return repo.replaceFantasyRosters(rows);
    }
}