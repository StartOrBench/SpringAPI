package com.example.StartOrBenchAPI.sobUserTeams;

import com.example.StartOrBenchAPI.sobUserTeams.dto.SobUserTeam;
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
class SobUserTeamRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    private SobUserTeamRepository repo;

    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final OffsetDateTime NOW = OffsetDateTime.now();

    @BeforeEach
    void setUp() {
        repo = new SobUserTeamRepository(jdbc);
    }

    private SobUserTeam sampleTeam() {
        return new SobUserTeam(TEAM_ID, USER_ID, 42L, NOW, NOW);
    }

    // --- findById ---

    @Test
    void findById_found_returnsTeam() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(TEAM_ID)))
                .thenReturn(List.of(sampleTeam()));

        Optional<SobUserTeam> result = repo.findById(TEAM_ID);

        assertThat(result).isPresent();
        assertThat(result.get().userTeamId()).isEqualTo(TEAM_ID);
        assertThat(result.get().sobUserId()).isEqualTo(USER_ID);
        assertThat(result.get().leagueId()).isEqualTo(42L);
    }

    @Test
    void findById_notFound_returnsEmpty() {
        UUID unknown = UUID.fromString("00000000-0000-0000-0000-000000000099");
        when(jdbc.query(anyString(), any(RowMapper.class), eq(unknown)))
                .thenReturn(List.of());

        Optional<SobUserTeam> result = repo.findById(unknown);

        assertThat(result).isEmpty();
    }

    // --- findByUserId ---

    @Test
    void findByUserId_returnsTeams() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of(sampleTeam()));

        List<SobUserTeam> results = repo.findByUserId(USER_ID);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).userTeamId()).isEqualTo(TEAM_ID);
    }

    @Test
    void findByUserId_noTeams_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of());

        List<SobUserTeam> results = repo.findByUserId(USER_ID);

        assertThat(results).isEmpty();
    }
}
