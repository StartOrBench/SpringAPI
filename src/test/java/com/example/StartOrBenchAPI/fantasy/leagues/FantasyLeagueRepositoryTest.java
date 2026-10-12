package com.example.StartOrBenchAPI.fantasy.leagues;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;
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
import java.util.UUID;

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
    private static final UUID COMMISSIONER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new FantasyLeagueRepository(jdbc, sqlLoader, new ObjectMapper());
    }

    private FantasyLeagueDto sampleLeague() {
        return new FantasyLeagueDto(1L, null, null, COMMISSIONER_ID, 2024, "Test League", Visibility.PRIVATE, JoinPolicy.COMMISSIONER_INVITE, 15, 10, null, null, null, NOW, NOW);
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

    @Test
    void isCommissioner_matchingRow_returnsTrue() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(1L), eq(COMMISSIONER_ID))).thenReturn(true);

        assertThat(repo.isCommissioner(1L, COMMISSIONER_ID)).isTrue();
    }

    @Test
    void isCommissioner_noRow_returnsFalse() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(1L), eq(COMMISSIONER_ID))).thenReturn(false);

        assertThat(repo.isCommissioner(1L, COMMISSIONER_ID)).isFalse();
    }

    @Test
    void canDeleteLeague_bindsLeagueThenUserTwice() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(1L), eq(COMMISSIONER_ID), eq(COMMISSIONER_ID)))
                .thenReturn(true);

        assertThat(repo.canDeleteLeague(1L, COMMISSIONER_ID)).isTrue();
    }

    @Test
    void canDeleteLeague_noAccess_returnsFalse() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(1L), eq(COMMISSIONER_ID), eq(COMMISSIONER_ID)))
                .thenReturn(false);

        assertThat(repo.canDeleteLeague(1L, COMMISSIONER_ID)).isFalse();
    }

    @Test
    void countTeams_returnsCount() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(1L))).thenReturn(7);

        assertThat(repo.countTeams(1L)).isEqualTo(7);
    }

    @Test
    void deleteLeague_rowDeleted_returnsTrue() {
        when(jdbc.update(anyString(), eq(1L))).thenReturn(1);

        assertThat(repo.deleteLeague(1L)).isTrue();
    }

    @Test
    void deleteLeague_noSuchLeague_returnsFalse() {
        when(jdbc.update(anyString(), eq(99L))).thenReturn(0);

        assertThat(repo.deleteLeague(99L)).isFalse();
    }
}
