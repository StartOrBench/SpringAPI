package com.example.StartOrBenchAPI.userTeamsRosters;

import com.example.StartOrBenchAPI.userTeamsRosters.dto.UserTeamRoster;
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

@WebMvcTest(UserTeamRosterController.class)
class UserTeamRosterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserTeamRosterRepository repo;

    private static final UUID ROSTER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID   = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final OffsetDateTime NOW = OffsetDateTime.now();

    private UserTeamRoster sampleEntry() {
        return new UserTeamRoster(1, ROSTER_ID, PLAYER_ID, null, NOW, NOW);
    }

    // --- GET /rosters/{id} ---

    @Test
    void getById_found_returns200() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(sampleEntry()));

        mockMvc.perform(get("/rosters/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.rosterId").value(ROSTER_ID.toString()))
                .andExpect(jsonPath("$.playerId").value(PLAYER_ID.toString()));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        when(repo.findById(999)).thenReturn(Optional.empty());

        mockMvc.perform(get("/rosters/999"))
                .andExpect(status().isNotFound());
    }

    // --- GET /rosters?rosterId={rosterId} ---

    @Test
    void getByRosterId_returnsEntries() throws Exception {
        when(repo.findByRosterId(ROSTER_ID)).thenReturn(List.of(sampleEntry()));

        mockMvc.perform(get("/rosters").param("rosterId", ROSTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].rosterId").value(ROSTER_ID.toString()));
    }

    @Test
    void getByRosterId_noEntries_returnsEmptyList() throws Exception {
        when(repo.findByRosterId(ROSTER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/rosters").param("rosterId", ROSTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // --- GET /rosters?userId={userId} ---

    @Test
    void getByUserId_returnsAllRosterEntries() throws Exception {
        when(repo.findByUserId(USER_ID)).thenReturn(List.of(sampleEntry()));

        mockMvc.perform(get("/rosters").param("userId", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].playerId").value(PLAYER_ID.toString()));
    }

    @Test
    void getByUserId_noEntries_returnsEmptyList() throws Exception {
        when(repo.findByUserId(USER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/rosters").param("userId", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
