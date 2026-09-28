package com.example.StartOrBenchAPI.stats.projections;

import com.example.StartOrBenchAPI.stats.projections.dto.PlayerProjectionUpsertDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NflPlayerProjectionService {
    private final NflPlayerProjectionRepository repo;

    public NflPlayerProjectionService(NflPlayerProjectionRepository repo) {
        this.repo = repo;
    }

    /** Upserts the projection batch all-or-nothing, so one bad row can't half-update a week. */
    @Transactional
    public int upsertProjections(List<PlayerProjectionUpsertDto> rows) {
        for (PlayerProjectionUpsertDto row : rows) {
            if (row.projPoints() == null && row.actualPoints() == null) {
                throw new IllegalArgumentException(
                        "Row for player " + row.playerId() + " season " + row.season() + " week " + row.week()
                                + " must set projPoints, actualPoints, or both");
            }
        }
        return repo.upsertBatch(rows);
    }
}
