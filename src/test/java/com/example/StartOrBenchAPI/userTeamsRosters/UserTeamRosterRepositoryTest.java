package com.example.StartOrBenchAPI.userTeamsRosters;

import com.example.StartOrBenchAPI.userTeamsRosters.dto.UserTeamRoster;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserTeamRosterRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    private UserTeamRosterRepository repo;

    private static final UUID ROSTER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID   = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final OffsetDateTime NOW = OffsetDateTime.now();

    @BeforeEach
    void setUp() {
        repo = new UserTeamRosterRepository(jdbc);
    }

    private UserTeamRoster sampleEntry() {
        return new UserTeamRoster(1, ROSTER_ID, PLAYER_ID, null, NOW, NOW);
    }

    // --- findById ---

    @Test
    void findById_found_returnsEntry() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(1)))
                .thenReturn(List.of(sampleEntry()));

        Optional<UserTeamRoster> result = repo.findById(1);

        assertThat(result).isPresent();
        assertThat(result.get().id()).isEqualTo(1);
        assertThat(result.get().rosterId()).isEqualTo(ROSTER_ID);
        assertThat(result.get().playerId()).isEqualTo(PLAYER_ID);
    }

    @Test
    void findById_notFound_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(999)))
                .thenReturn(List.of());

        Optional<UserTeamRoster> result = repo.findById(999);

        assertThat(result).isEmpty();
    }

    // --- findByRosterId ---

    @Test
    void findByRosterId_returnsEntries() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(ROSTER_ID)))
                .thenReturn(List.of(sampleEntry()));

        List<UserTeamRoster> results = repo.findByRosterId(ROSTER_ID);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).rosterId()).isEqualTo(ROSTER_ID);
    }

    @Test
    void findByRosterId_noEntries_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(ROSTER_ID)))
                .thenReturn(List.of());

        List<UserTeamRoster> results = repo.findByRosterId(ROSTER_ID);

        assertThat(results).isEmpty();
    }

    // --- findByUserId ---

    @Test
    void findByUserId_returnsAllEntriesAcrossTeams() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of(sampleEntry()));

        List<UserTeamRoster> results = repo.findByUserId(USER_ID);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).playerId()).isEqualTo(PLAYER_ID);
    }

    @Test
    void findByUserId_noEntries_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of());

        List<UserTeamRoster> results = repo.findByUserId(USER_ID);

        assertThat(results).isEmpty();
    }
}
