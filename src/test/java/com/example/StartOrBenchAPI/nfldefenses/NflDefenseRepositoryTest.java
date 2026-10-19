package com.example.StartOrBenchAPI.nfldefenses;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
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
    @Mock private SqlLoader sqlLoader;

    private NflDefenseRepository repo;

    private static final NflDefenseDto KC = new NflDefenseDto(
            UUID.fromString("00000000-0000-0000-0000-0000000000d1"), "KC", "Kansas City Chiefs");

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new NflDefenseRepository(jdbc, sqlLoader);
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
}
