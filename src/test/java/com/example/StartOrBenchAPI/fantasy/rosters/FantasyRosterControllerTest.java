package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.rosters.dto.FantasyRosterDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosteredAssetDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FantasyRosterController.class)
@AutoConfigureMockMvc(addFilters = false)
class FantasyRosterControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FantasyRosterRepository repo;

    @MockitoBean
    private JwtUtil jwtUtil;

    @MockitoBean
    private FantasyRosterService service;

    private static final UUID ROSTER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID USER_ID   = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final OffsetDateTime NOW = OffsetDateTime.now();

    private FantasyRosterDto sampleEntry() {
        return new FantasyRosterDto(1, ROSTER_ID, PLAYER_ID, null, false, NOW, NOW, "KC", null);
    }

    @Test
    void getById_found_returns200() throws Exception {
        when(repo.findById(1)).thenReturn(Optional.of(sampleEntry()));

        mockMvc.perform(get("/fantasy/rosters/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.rosterId").value(ROSTER_ID.toString()))
                .andExpect(jsonPath("$.playerId").value(PLAYER_ID.toString()));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        when(repo.findById(999)).thenReturn(Optional.empty());

        mockMvc.perform(get("/fantasy/rosters/999"))
                .andExpect(status().isNotFound());
    }

    @Test
    void getByRosterId_returnsEntries() throws Exception {
        when(repo.findByRosterId(ROSTER_ID)).thenReturn(List.of(sampleEntry()));

        mockMvc.perform(get("/fantasy/rosters").param("rosterId", ROSTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].rosterId").value(ROSTER_ID.toString()));
    }

    @Test
    void getByRosterId_noEntries_returnsEmptyList() throws Exception {
        when(repo.findByRosterId(ROSTER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/fantasy/rosters").param("rosterId", ROSTER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void getByUserIdAndTeamId_returnsTeamRosterEntries() throws Exception {
        when(repo.findByUserIdAndRosterId(USER_ID, ROSTER_ID)).thenReturn(List.of(sampleEntry()));

        mockMvc.perform(get("/fantasy/rosters/" + USER_ID + "/" + ROSTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].rosterId").value(ROSTER_ID.toString()));
    }

    @Test
    void getByUserIdAndTeamId_noEntries_returnsEmptyList() throws Exception {
        when(repo.findByUserIdAndRosterId(USER_ID, ROSTER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/fantasy/rosters/" + USER_ID + "/" + ROSTER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void getByUserId_returnsAllRosterEntries() throws Exception {
        when(repo.findByUserId(USER_ID)).thenReturn(List.of(sampleEntry()));

        mockMvc.perform(get("/fantasy/rosters").param("userId", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].playerId").value(PLAYER_ID.toString()));
    }

    @Test
    void getByUserId_noEntries_returnsEmptyList() throws Exception {
        when(repo.findByUserId(USER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/fantasy/rosters").param("userId", USER_ID.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void getAssetsByLeagueId_returnsEveryRosteredPlayerAndDefense() throws Exception {
        UUID def = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
        when(repo.findAssetsByLeagueId(42L)).thenReturn(List.of(
                new RosteredAssetDto(PLAYER_ID, null, ROSTER_ID),
                new RosteredAssetDto(null, def, ROSTER_ID)));

        mockMvc.perform(get("/fantasy/rosters").param("leagueId", "42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].playerId").value(PLAYER_ID.toString()))
                .andExpect(jsonPath("$[0].rosterId").value(ROSTER_ID.toString()))
                .andExpect(jsonPath("$[1].defId").value(def.toString()));
    }

    @Test
    void getByUserIdAndLeagueId_stillWinsWhenBothParamsAreSent() throws Exception {
        when(repo.findByUserIdAndLeagueId(USER_ID, 42L)).thenReturn(List.of());

        mockMvc.perform(get("/fantasy/rosters").param("userId", USER_ID.toString()).param("leagueId", "42"))
                .andExpect(status().isOk());
        verify(repo).findByUserIdAndLeagueId(USER_ID, 42L);
        verify(repo, never()).findAssetsByLeagueId(42L);
    }
}
