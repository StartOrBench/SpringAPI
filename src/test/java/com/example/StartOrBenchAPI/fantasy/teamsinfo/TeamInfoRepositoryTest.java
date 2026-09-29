package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import java.math.BigDecimal;
import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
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
class TeamInfoRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private SqlLoader sqlLoader;

    private TeamInfoRepository repo;

    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new TeamInfoRepository(jdbc, sqlLoader);
    }

    private TeamInfoDto sampleTeam() {
        return new TeamInfoDto(TEAM_ID, USER_ID, 42L, BigDecimal.valueOf(100), 5, 3, "My Team", "John");
    }

    @Test
    void findById_found_returnsTeam() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(TEAM_ID)))
                .thenReturn(List.of(sampleTeam()));

        Optional<TeamInfoDto> result = repo.findById(TEAM_ID);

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

        Optional<TeamInfoDto> result = repo.findById(unknown);

        assertThat(result).isEmpty();
    }

    @Test
    void findByUserId_returnsTeams() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of(sampleTeam()));

        List<TeamInfoDto> results = repo.findByUserId(USER_ID);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).userTeamId()).isEqualTo(TEAM_ID);
    }

    @Test
    void findByUserId_noTeams_returnsEmptyList() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(USER_ID)))
                .thenReturn(List.of());

        List<TeamInfoDto> results = repo.findByUserId(USER_ID);

        assertThat(results).isEmpty();
    }

    @Test
    void createCommissionerTeam_returnsCreatedTeam() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(42L), eq("My Team"), eq(USER_ID)))
                .thenReturn(List.of(sampleTeam()));

        Optional<TeamInfoDto> result = repo.createCommissionerTeam(42L, USER_ID, "My Team");

        assertThat(result).contains(sampleTeam());
    }

    @Test
    void createCommissionerTeam_userNotFound_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(42L), eq("My Team"), eq(USER_ID)))
                .thenReturn(List.of());

        Optional<TeamInfoDto> result = repo.createCommissionerTeam(42L, USER_ID, "My Team");

        assertThat(result).isEmpty();
    }
}
