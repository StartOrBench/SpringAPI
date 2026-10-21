package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyLiveStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NflPlayerWeeklyStatsService {
    private final NflPlayerWeeklyStatsRepository repo;

    public NflPlayerWeeklyStatsService(NflPlayerWeeklyStatsRepository repo) {
        this.repo = repo;
    }

    /** Upserts the final weekly rows all-or-nothing. */
    @Transactional
    public int upsertStats(List<NflPlayerWeeklyStatsDto> rows) {
        return repo.upsertBatch(rows);
    }

    /** Upserts the live box-score rows all-or-nothing. */
    @Transactional
    public int upsertLiveStats(List<NflPlayerWeeklyLiveStatsDto> rows) {
        return repo.upsertLiveBatch(rows);
    }
}
