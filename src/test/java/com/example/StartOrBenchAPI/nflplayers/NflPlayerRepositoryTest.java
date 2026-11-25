package com.example.StartOrBenchAPI.nflplayers;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NflPlayerRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private SqlLoader sqlLoader;

    @Mock
    private NamedParameterJdbcTemplate namedJdbc;

    private NflPlayerRepository repo;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new NflPlayerRepository(jdbc, sqlLoader, namedJdbc);
    }

    private NflPlayerSummaryDto samplePlayer() {
        return new NflPlayerSummaryDto(
                PLAYER_ID, "Patrick Mahomes", "QB",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null
        );
    }

    @Test
    void findById_found_returnsPlayer() {
        when(jdbc.query(anyString(), any(RowMapper.class), isNull(), eq(PLAYER_ID)))
                .thenReturn(List.of(samplePlayer()));

        Optional<NflPlayerSummaryDto> result = repo.findById(PLAYER_ID, null);

        assertThat(result).isPresent();
        assertThat(result.get().id()).isEqualTo(PLAYER_ID);
        assertThat(result.get().name()).isEqualTo("Patrick Mahomes");
        assertThat(result.get().position()).isEqualTo("QB");
    }

    @Test
    void findById_notFound_returnsEmpty() {
        UUID unknown = UUID.fromString("00000000-0000-0000-0000-000000000099");
        when(jdbc.query(anyString(), any(RowMapper.class), isNull(), eq(unknown)))
                .thenReturn(List.of());

        Optional<NflPlayerSummaryDto> result = repo.findById(unknown, null);

        assertThat(result).isEmpty();
    }

    @Test
    void searchByName_returnsMatchingPlayers() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("%mahomes%")))
                .thenReturn(List.of(samplePlayer()));

        List<NflPlayerSummaryDto> results = repo.searchByName("mahomes");

        assertThat(results).hasSize(1);
        assertThat(results.get(0).name()).isEqualTo("Patrick Mahomes");
    }

    @Test
    void searchByName_noMatches_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("%zzz%")))
                .thenReturn(List.of());

        List<NflPlayerSummaryDto> results = repo.searchByName("zzz");

        assertThat(results).isEmpty();
    }
}
