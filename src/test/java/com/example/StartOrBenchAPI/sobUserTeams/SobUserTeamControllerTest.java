package com.example.StartOrBenchAPI.sobUserTeams;

import com.example.StartOrBenchAPI.sobUserTeams.dto.SobUserTeam;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(SobUserTeamController.class)
class SobUserTeamControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private SobUserTeamRepository repo;

    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final OffsetDateTime NOW = OffsetDateTime.now();

    private SobUserTeam sampleTeam() {
        return new SobUserTeam(TEAM_ID, USER_ID, 42L, NOW, NOW);
    }

    // --- GET /user-teams/{userTeamId} ---

    @Test
    void getById_found_returns200() throws Exception {
        when(repo.findById(TEAM_ID)).thenReturn(Optional.of(sampleTeam()));

        mockMvc.perform(get("/user-teams/" + TEAM_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.userTeamId").value(TEAM_ID.toString()))
                .andExpect(jsonPath("$.sobUserId").value(USER_ID.toString()))
                .andExpect(jsonPath("$.leagueId").value(42));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        UUID unknown = UUID.fromString("00000000-0000-0000-0000-000000000099");
        when(repo.findById(unknown)).thenReturn(Optional.empty());

        mockMvc.perform(get("/user-teams/" + unknown))
                .andExpect(status().isNotFound());
    }

    @Test
    void getById_invalidUuid_returns400() throws Exception {
        mockMvc.perform(get("/user-teams/not-a-uuid"))
                .andExpect(status().isBadRequest());
    }

    // --- GET /user-teams?userId={userId} ---

    @Test
    void getByUserId_returnsTeams() throws Exception {
        when(repo.findByUserId(USER_ID)).thenReturn(List.of(sampleTeam()));

        mockMvc.perform(get("/user-teams").param("userId", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].userTeamId").value(TEAM_ID.toString()))
                .andExpect(jsonPath("$[0].leagueId").value(42));
    }

    @Test
    void getByUserId_noTeams_returnsEmptyList() throws Exception {
        when(repo.findByUserId(USER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/user-teams").param("userId", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
