package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.FantasyTeamInfoDto;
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
class FantasyTeamRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private SqlLoader sqlLoader;

    private FantasyTeamRepository repo;

    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new FantasyTeamRepository(jdbc, sqlLoader);
    }

    private FantasyTeamInfoDto sampleTeam() {
        return new FantasyTeamInfoDto(TEAM_ID, USER_ID, 42L, 100, 5, 3, "My Team", "John", NOW, NOW);
    }

    @Test
    void findById_found_returnsTeam() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(TEAM_ID)))
                .thenReturn(List.of(sampleTeam()));

        Optional<FantasyTeamInfoDto> result = repo.findById(TEAM_ID);

        assertThat(result).isPresent();
        assertThat(result.get().userTeamId()).isEqualTo(TEAM_ID);
        assertThat(result.get().userId()).isEqualTo(USER_ID);
        assertThat(result.get().leagueId()).isEqualTo(42L);
        assertThat(result.get().teamName()).isEqualTo("My Team");
    }

    @Test
    void findById_notFound_returnsEmpty() {
        UUID unknown = UUID.fromString("00000000-0000-0000-0000-000000000099");
        when(jdbc.query(anyString(), any(RowMapper.class), eq(unknown)))
                .thenReturn(List.of());

        Optional<FantasyTeamInfoDto> result = repo.findById(unknown);

        assertThat(result).isEmpty();
    }

    @Test
    void findByUserId_returnsTeams() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of(sampleTeam()));

        List<FantasyTeamInfoDto> results = repo.findByUserId(USER_ID);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).userTeamId()).isEqualTo(TEAM_ID);
    }

    @Test
    void findByUserId_noTeams_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of());

        List<FantasyTeamInfoDto> results = repo.findByUserId(USER_ID);

        assertThat(results).isEmpty();
    }
}
