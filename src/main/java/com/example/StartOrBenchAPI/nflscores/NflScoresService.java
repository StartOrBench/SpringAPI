package com.example.StartOrBenchAPI.nflscores;

import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class NflScoresService {
    private final NflScoresRepository repo;

    public NflScoresService(NflScoresRepository repo)
    {
        this.repo = repo;
    }

    /** Upserts the scoreboard batch all-or-nothing, so one bad game can't half-update a poll. */
    @Transactional
    public int upsertScoreboard(List<NflScoresDto> games)
    {
        return repo.upsertScoreboard(games);
    }
}
