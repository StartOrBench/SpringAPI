package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.stats.season.dto.NflTeamSeasonStatsDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NflTeamSeasonStatsService {
    private final NflTeamSeasonStatsRepository repo;

    public NflTeamSeasonStatsService(NflTeamSeasonStatsRepository repo) {
        this.repo = repo;
    }

    /** Upserts the final season team rows all-or-nothing. */
    @Transactional
    public int upsertStats(List<NflTeamSeasonStatsDto> rows) {
        return repo.upsertBatch(rows);
    }
}
