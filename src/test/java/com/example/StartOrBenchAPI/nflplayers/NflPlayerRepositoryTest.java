package com.example.StartOrBenchAPI.nflplayers;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.time.LocalDate;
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

    private NflPlayerRepository repo;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new NflPlayerRepository(jdbc, sqlLoader);
    }

    private NflPlayerDto samplePlayer() {
        return new NflPlayerDto(
                PLAYER_ID, 1234, "KC", 15,
                "Patrick", "Mahomes", "Patrick Mahomes",
                "QB", "OFF", true, "Active",
                "6'3\"", 230, LocalDate.of(1995, 9, 17),
                7, "https://example.com/mahomes.png"
        );
    }

    @Test
    void findById_found_returnsPlayer() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(PLAYER_ID)))
                .thenReturn(List.of(samplePlayer()));

        Optional<NflPlayerDto> result = repo.findById(PLAYER_ID);

        assertThat(result).isPresent();
        assertThat(result.get().playerId()).isEqualTo(PLAYER_ID);
        assertThat(result.get().fullName()).isEqualTo("Patrick Mahomes");
        assertThat(result.get().position()).isEqualTo("QB");
    }

    @Test
    void findById_notFound_returnsEmpty() {
        UUID unknown = UUID.fromString("00000000-0000-0000-0000-000000000099");
        when(jdbc.query(anyString(), any(RowMapper.class), eq(unknown)))
                .thenReturn(List.of());

        Optional<NflPlayerDto> result = repo.findById(unknown);

        assertThat(result).isEmpty();
    }

    @Test
    void searchByName_returnsMatchingPlayers() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("%mahomes%")))
                .thenReturn(List.of(samplePlayer()));

        List<NflPlayerDto> results = repo.searchByName("mahomes");

        assertThat(results).hasSize(1);
        assertThat(results.get(0).fullName()).isEqualTo("Patrick Mahomes");
    }

    @Test
    void searchByName_noMatches_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("%zzz%")))
                .thenReturn(List.of());

        List<NflPlayerDto> results = repo.searchByName("zzz");

        assertThat(results).isEmpty();
    }
}
