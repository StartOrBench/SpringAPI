package com.example.StartOrBenchAPI.fantasy.leagues;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FantasyLeagueRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private SqlLoader sqlLoader;

    private FantasyLeagueRepository repo;

    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new FantasyLeagueRepository(jdbc, sqlLoader, new ObjectMapper());
    }

    private FantasyLeagueDto sampleLeague() {
        return new FantasyLeagueDto(1L, null, null, 2024, "Test League", 15, 10, null, null, NOW, NOW);
    }

    @Test
    void findById_found_returnsLeague() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1L)))
                .thenReturn(List.of(sampleLeague()));

        Optional<FantasyLeagueDto> result = repo.findById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().leagueId()).isEqualTo(1L);
        assertThat(result.get().leagueName()).isEqualTo("Test League");
        assertThat(result.get().season()).isEqualTo(2024);
    }

    @Test
    void findById_notFound_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(99L)))
                .thenReturn(List.of());

        Optional<FantasyLeagueDto> result = repo.findById(99L);

        assertThat(result).isEmpty();
    }
}
