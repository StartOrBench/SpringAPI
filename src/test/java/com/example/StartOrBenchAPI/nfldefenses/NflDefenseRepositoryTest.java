package com.example.StartOrBenchAPI.nfldefenses;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseLiveStatsDto;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import org.mockito.ArgumentCaptor;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NflDefenseRepositoryTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private NamedParameterJdbcTemplate namedJdbc;
    @Mock private SqlLoader sqlLoader;

    private NflDefenseRepository repo;

    private static final NflDefenseDto KC = new NflDefenseDto(
            UUID.fromString("00000000-0000-0000-0000-0000000000d1"), "KC", "Kansas City Chiefs");

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new NflDefenseRepository(jdbc, namedJdbc, sqlLoader);
    }

    @Test
    void findAll_returnsDefenses() {
        when(jdbc.query(anyString(), any(RowMapper.class))).thenReturn(List.of(KC));

        assertThat(repo.findAll()).containsExactly(KC);
    }

    @Test
    void findByTeamAbbr_found() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("KC"))).thenReturn(List.of(KC));

        assertThat(repo.findByTeamAbbr("KC")).contains(KC);
    }

    @Test
    void findByTeamAbbr_unknown_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("ZZZ"))).thenReturn(List.of());

        assertThat(repo.findByTeamAbbr("ZZZ")).isEmpty();
    }

    @Test
    void findWeeklyStats_bindsTeamSeasonWeekInOrder() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("KC"), eq(2025), eq(3))).thenReturn(List.of());

        assertThat(repo.findWeeklyStats("KC", 2025, 3)).isEmpty();
        verify(jdbc).query(anyString(), any(RowMapper.class), eq("KC"), eq(2025), eq(3));
    }

    @Test
    void findFantasyStats_bindsTeamSeasonWeekAndLoadsFantasySql() {
        when(sqlLoader.load("/nfldefenses/fantasyStats.sql")).thenReturn("FANTASY");

        repo.findFantasyStats("SEA", 2026, 6);

        verify(jdbc).query(eq("FANTASY"), any(org.springframework.jdbc.core.RowMapper.class), eq("SEA"), eq(2026), eq(6));
    }

    @Test
    void findAllFantasyStats_bindsSeasonWeekAndLoadsBulkFantasySql() {
        when(sqlLoader.load("/nfldefenses/fantasyStatsAll.sql")).thenReturn("FANTASY_ALL");

        repo.findAllFantasyStats(2026, 6);

        verify(jdbc).query(eq("FANTASY_ALL"), any(RowMapper.class), eq(2026), eq(6));
    }

    @Test
    void findAllFantasyStats_none_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(2026), eq(99))).thenReturn(List.of());

        assertThat(repo.findAllFantasyStats(2026, 99)).isEmpty();
    }

    @Test
    void upsertLiveBatch_loadsTheUpsertSqlAndBindsByName() {
        UUID sea = UUID.fromString("00000000-0000-0000-0000-0000000000d2");
        when(sqlLoader.load("/upserts/nfl_defense_weekly_stats.sql")).thenReturn("UPSERT");
        when(namedJdbc.batchUpdate(eq("UPSERT"), any(SqlParameterSource[].class))).thenReturn(new int[]{1});

        int written = repo.upsertLiveBatch(List.of(StatsFixtures.record(NflDefenseLiveStatsDto.class,
                java.util.Map.of("defId", sea, "season", 2026, "week", 6, "pointsAllowed", 17))));

        assertThat(written).isEqualTo(1);
        ArgumentCaptor<SqlParameterSource[]> batch = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq("UPSERT"), batch.capture());
        assertThat(batch.getValue()[0].getValue("pointsAllowed")).isEqualTo(17);
        assertThat(batch.getValue()[0].getValue("fantasyPointsPpr")).isNull();
    }
}
