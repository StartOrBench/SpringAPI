package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NflPlayerSeasonStatsService {
    private final NflPlayerSeasonStatsRepository repo;

    public NflPlayerSeasonStatsService(NflPlayerSeasonStatsRepository repo) {
        this.repo = repo;
    }

    /** Upserts the final season rows all-or-nothing. */
    @Transactional
    public int upsertStats(List<NflPlayerSeasonStatsDto> rows) {
        return repo.upsertBatch(rows);
    }
}
