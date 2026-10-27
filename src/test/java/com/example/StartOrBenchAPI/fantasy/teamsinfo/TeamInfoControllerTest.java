package com.example.StartOrBenchAPI.fantasy.teamsinfo;

import java.math.BigDecimal;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamStandingsDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TeamInfoController.class)
@AutoConfigureMockMvc(addFilters = false)
class TeamInfoControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private TeamInfoRepository repo;

    // The controller takes the service as well as the repository, so the slice
    // needs both mocked or the context fails to start and every test in the
    // class errors out.
    @MockitoBean
    private TeamInfoService service;

    @MockitoBean
    private JwtUtil jwtUtil;

    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    private TeamInfoDto sampleTeam() {
        return new TeamInfoDto(TEAM_ID, USER_ID, 42L, BigDecimal.valueOf(100), 5, 3, "My Team", "John");
    }

    @Test
    void getById_found_returns200() throws Exception {
        when(repo.findById(TEAM_ID)).thenReturn(Optional.of(sampleTeam()));

        mockMvc.perform(get("/fantasy/teams/" + TEAM_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userTeamId").value(TEAM_ID.toString()))
                .andExpect(jsonPath("$.userId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.leagueId").value(42))
                .andExpect(jsonPath("$.teamName").value("My Team"));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        UUID unknown = UUID.fromString("00000000-0000-0000-0000-000000000099");
        when(repo.findById(unknown)).thenReturn(Optional.empty());

        mockMvc.perform(get("/fantasy/teams/" + unknown))
                .andExpect(status().isNotFound());
    }

    @Test
    void getById_invalidUuid_returns400() throws Exception {
        mockMvc.perform(get("/fantasy/teams/not-a-uuid"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getByUserId_returnsTeams() throws Exception {
        when(repo.findByUserId(USER_ID)).thenReturn(List.of(sampleTeam()));

        mockMvc.perform(get("/fantasy/teams").param("userId", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userTeamId").value(TEAM_ID.toString()))
                .andExpect(jsonPath("$[0].leagueId").value(42));
    }

    @Test
    void getByUserId_noTeams_returnsEmptyList() throws Exception {
        when(repo.findByUserId(USER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/fantasy/teams").param("userId", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void getByLeagueId_returnsTeams() throws Exception {
        when(repo.findByLeagueId(42L)).thenReturn(List.of(sampleTeam()));

        mockMvc.perform(get("/fantasy/teams").param("leagueId", "42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userTeamId").value(TEAM_ID.toString()))
                .andExpect(jsonPath("$[0].leagueId").value(42));
    }

    @Test
    void getByLeagueId_noTeams_returnsEmptyList() throws Exception {
        when(repo.findByLeagueId(42L)).thenReturn(List.of());

        mockMvc.perform(get("/fantasy/teams").param("leagueId", "42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void postLeagueStandingsBatch_bindsCurrentWeek() throws Exception {
        when(service.updateLeagueStandings(anyList())).thenReturn(1);

        mockMvc.perform(post("/fantasy/teams/standings/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"league_id": 1, "provider_team_id": 3, "provider_user_id": "996141837163364352",
                                  "team_name": "RB University", "owner_name": "zang173",
                                  "wins": 4, "losses": 2, "tot_points": 411, "current_week": 4}]"""))
                .andExpect(status().isOk());

        verify(service).updateLeagueStandings(List.of(
                new TeamStandingsDto(1L, 3, "RB University", "zang173", 4, 2, BigDecimal.valueOf(411), 4)));
    }

    @Test
    void postLeagueStandingsBatch_nonPositiveWeek_returns400() throws Exception {
        mockMvc.perform(post("/fantasy/teams/standings/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"league_id": 1, "provider_team_id": 3, "team_name": "RB University",
                                  "owner_name": "zang173", "wins": 4, "losses": 2, "tot_points": 411,
                                  "current_week": 0}]"""))
                .andExpect(status().isBadRequest());
    }
}
