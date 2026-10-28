package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FantasyRosterRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private SqlLoader sqlLoader;

    @Mock
    private NamedParameterJdbcTemplate namedJdbc;

    private FantasyRosterRepository repo;

    private static final UUID ROSTER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID   = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final OffsetDateTime NOW = OffsetDateTime.now();

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new FantasyRosterRepository(jdbc, sqlLoader, namedJdbc);
    }

    private FantasyRosterDto sampleEntry() {
        return new FantasyRosterDto(1, ROSTER_ID, PLAYER_ID, null, false, NOW, NOW, "KC", null);
    }

    @Test
    void findById_found_returnsEntry() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1)))
                .thenReturn(List.of(sampleEntry()));

        Optional<FantasyRosterDto> result = repo.findById(1);

        assertThat(result).isPresent();
        assertThat(result.get().id()).isEqualTo(1);
        assertThat(result.get().rosterId()).isEqualTo(ROSTER_ID);
        assertThat(result.get().playerId()).isEqualTo(PLAYER_ID);
    }

    @Test
    void findById_notFound_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(999)))
                .thenReturn(List.of());

        Optional<FantasyRosterDto> result = repo.findById(999);

        assertThat(result).isEmpty();
    }

    @Test
    void findByRosterId_returnsEntries() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(ROSTER_ID)))
                .thenReturn(List.of(sampleEntry()));

        List<FantasyRosterDto> results = repo.findByRosterId(ROSTER_ID);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).rosterId()).isEqualTo(ROSTER_ID);
    }

    @Test
    void findByRosterId_noEntries_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(ROSTER_ID)))
                .thenReturn(List.of());

        List<FantasyRosterDto> results = repo.findByRosterId(ROSTER_ID);

        assertThat(results).isEmpty();
    }

    @Test
    void findByUserIdAndRosterId_returnsTeamRosterEntries() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID), eq(ROSTER_ID)))
                .thenReturn(List.of(sampleEntry()));

        List<FantasyRosterDto> results = repo.findByUserIdAndRosterId(USER_ID, ROSTER_ID);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).rosterId()).isEqualTo(ROSTER_ID);
    }

    @Test
    void findByUserIdAndRosterId_noEntries_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID), eq(ROSTER_ID)))
                .thenReturn(List.of());

        List<FantasyRosterDto> results = repo.findByUserIdAndRosterId(USER_ID, ROSTER_ID);

        assertThat(results).isEmpty();
    }

    @Test
    void findByUserId_returnsAllEntriesAcrossTeams() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of(sampleEntry()));

        List<FantasyRosterDto> results = repo.findByUserId(USER_ID);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).playerId()).isEqualTo(PLAYER_ID);
    }

    @Test
    void findByUserId_noEntries_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of());

        List<FantasyRosterDto> results = repo.findByUserId(USER_ID);

        assertThat(results).isEmpty();
    }

    @Test
    void setStarters_bindsTeamAndEntryIds() {
        when(namedJdbc.update(anyString(), any(org.springframework.jdbc.core.namedparam.SqlParameterSource.class))).thenReturn(2);

        assertThat(repo.setStarters(ROSTER_ID, List.of(5, 9))).isEqualTo(2);

        org.mockito.ArgumentCaptor<org.springframework.jdbc.core.namedparam.SqlParameterSource> params =
                org.mockito.ArgumentCaptor.forClass(org.springframework.jdbc.core.namedparam.SqlParameterSource.class);
        org.mockito.Mockito.verify(namedJdbc).update(anyString(), params.capture());
        assertThat(params.getValue().getValue("rosterId")).isEqualTo(ROSTER_ID);
        assertThat(params.getValue().getValue("ids")).isEqualTo(List.of(5, 9));
    }

    @Test
    void setStarters_noStarters_usesNonMatchingSentinelSoInClauseIsValid() {
        when(namedJdbc.update(anyString(), any(org.springframework.jdbc.core.namedparam.SqlParameterSource.class))).thenReturn(0);

        repo.setStarters(ROSTER_ID, List.of());

        org.mockito.ArgumentCaptor<org.springframework.jdbc.core.namedparam.SqlParameterSource> params =
                org.mockito.ArgumentCaptor.forClass(org.springframework.jdbc.core.namedparam.SqlParameterSource.class);
        org.mockito.Mockito.verify(namedJdbc).update(anyString(), params.capture());
        assertThat(params.getValue().getValue("ids")).isEqualTo(List.of(-1));
    }
}
