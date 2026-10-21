package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflTeamWeeklyStatsDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NflTeamWeeklyStatsService {
    private final NflTeamWeeklyStatsRepository repo;

    public NflTeamWeeklyStatsService(NflTeamWeeklyStatsRepository repo) {
        this.repo = repo;
    }

    /** Upserts the final weekly team rows all-or-nothing. */
    @Transactional
    public int upsertStats(List<NflTeamWeeklyStatsDto> rows) {
        return repo.upsertBatch(rows);
    }
}
