package com.example.StartOrBenchAPI.nfldefenses;

import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseLiveStatsDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NflDefenseService {
    private final NflDefenseRepository repo;

    public NflDefenseService(NflDefenseRepository repo) {
        this.repo = repo;
    }

    /** Upserts the live D/ST rows all-or-nothing. */
    @Transactional
    public int upsertLiveStats(List<NflDefenseLiveStatsDto> rows) {
        return repo.upsertLiveBatch(rows);
    }
}
