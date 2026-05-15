package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSimplifiedStatsDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class NflPlayerSeasonStatsRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public NflPlayerSeasonStatsRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }
    public Optional<NflPlayerSeasonStatsDto> getPlayerSimplifiedSeasonStats(UUID playerId, int seasonId) {
        return null;
    }
    public Optional<NflPlayerSeasonStatsDto> getPlayerSeasonStats(UUID playerId, int seasonId) {
        return null;
    }

    public Optional<List<NflPlayerSimplifiedStatsDto>> getNflTeamPlayersSimplifiedSeasonStats(int nflTeamId, int season) {
        return null;
    }

    public Optional<List<NflPlayerSeasonStatsDto>> getNflTeamPlayersSeasonStats(int nflTeamId, int season) {
        return null;
    }

}
