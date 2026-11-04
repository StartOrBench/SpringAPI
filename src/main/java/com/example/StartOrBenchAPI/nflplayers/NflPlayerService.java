package com.example.StartOrBenchAPI.nflplayers;

import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NflPlayerService {
    private final NflPlayerRepository repo;

    public NflPlayerService(NflPlayerRepository repo) {
        this.repo = repo;
    }

    /** Upserts the updated player list all-or-nothing. */
    @Transactional
    public int upsertPlayers(List<NflPlayerDto> rows) {
        return repo.upsertBatch(rows);
    }
}
