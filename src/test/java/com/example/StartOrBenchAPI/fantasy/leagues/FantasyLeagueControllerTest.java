package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.JoinCodeDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.UpdateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import java.math.BigDecimal;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

@WebMvcTest(FantasyLeagueController.class)
@AutoConfigureMockMvc(addFilters = false)
class FantasyLeagueControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FantasyLeagueRepository repo;

    @MockitoBean
    private LeagueService service;

    @MockitoBean
    private JwtUtil jwtUtil;

    private static final Timestamp NOW = Timestamp.from(Instant.now());
    private static final UUID COMMISSIONER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private FantasyLeagueDto sampleLeague() {
        return new FantasyLeagueDto(1L, null, null, COMMISSIONER_ID, 2024, "Test League", Visibility.PRIVATE, JoinPolicy.COMMISSIONER_INVITE, 15, 10, null, null, null, NOW, NOW);
    }

    @Test
    void getById_found_returns200() throws Exception {
        when(repo.findById(1L)).thenReturn(Optional.of(sampleLeague()));

        mockMvc.perform(get("/fantasy/leagues/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leagueId").value(1))
                .andExpect(jsonPath("$.leagueName").value("Test League"))
                .andExpect(jsonPath("$.season").value(2024))
                .andExpect(jsonPath("$.rosterSize").value(15))
                .andExpect(jsonPath("$.numTeams").value(10));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        when(repo.findById(99L)).thenReturn(Optional.empty());

        mockMvc.perform(get("/fantasy/leagues/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createNewFantasyLeague_validRequest_returnsCreatedLeague() throws Exception {
        when(service.createNewLeague(eq(COMMISSIONER_ID), any()))
                .thenReturn(Optional.of(sampleLeague()));

        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(COMMISSIONER_ID.toString(), null));
        try {
            mockMvc.perform(post("/fantasy/leagues/create")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "leagueName": "Test League",
                                      "season": 2026,
                                      "numTeams": 12,
                                      "commissionerTeamNames": "Commissioner's Team",
                                      "visibility": "PRIVATE",
                                      "joinPolicy": "COMMISSIONER_INVITE",
                                      "rosterPreset": "STANDARD",
                                      "scoringPreset": "FULL_PPR"
                                    }
                                    """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.leagueId").value(1))
                    .andExpect(jsonPath("$.leagueName").value("Test League"));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void createNewFantasyLeague_blankCommissionerTeamName_returns400() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(COMMISSIONER_ID.toString(), null));
        try {
            mockMvc.perform(post("/fantasy/leagues/create")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("""
                                    {
                                      "leagueName": "Test League",
                                      "season": 2026,
                                      "numTeams": 12,
                                      "commissionerTeamNames": "",
                                      "visibility": "PRIVATE",
                                      "joinPolicy": "COMMISSIONER_INVITE",
                                      "rosterPreset": "STANDARD",
                                      "scoringPreset": "FULL_PPR"
                                    }
                                    """))
                    .andExpect(status().isBadRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void updateFantasyLeague_validRequest_returnsUpdatedLeague() throws Exception {
        when(service.updateLeague(eq(1L), any(UpdateLeagueDto.class))).thenReturn(sampleLeague());

        mockMvc.perform(put("/fantasy/leagues/update/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leagueName": "Renamed", "numTeams": 12, "visibility": "PUBLIC"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leagueId").value(1))
                .andExpect(jsonPath("$.commissionerId").value(COMMISSIONER_ID.toString()))
                .andExpect(jsonPath("$.visibility").value("PRIVATE"));
    }

    @Test
    void updateFantasyLeague_blankName_returns400() throws Exception {
        mockMvc.perform(put("/fantasy/leagues/update/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"leagueName": "   "}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateFantasyLeague_nonPositiveNumTeams_returns400() throws Exception {
        mockMvc.perform(put("/fantasy/leagues/update/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"numTeams": 0}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void updateFantasyLeague_serviceRejects_passesThroughStatus() throws Exception {
        when(service.updateLeague(eq(1L), any(UpdateLeagueDto.class)))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "season started"));

        mockMvc.perform(put("/fantasy/leagues/update/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"rosterPreset": "STANDARD", "scoringPreset": "FULL_PPR"}
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void deleteFantasyLeague_returns204() throws Exception {
        mockMvc.perform(delete("/fantasy/leagues/1"))
                .andExpect(status().isNoContent());

        verify(service).deleteLeague(1L);
    }

    @Test
    void deleteFantasyLeague_noSuchLeague_returns404() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"))
                .when(service).deleteLeague(99L);

        mockMvc.perform(delete("/fantasy/leagues/99"))
                .andExpect(status().isNotFound());
    }

    @Test
    void createJoinCode_returnsCode() throws Exception {
        when(service.createOrRotateJoinCode(1L)).thenReturn(new JoinCodeDto("ABCD2345"));

        mockMvc.perform(post("/fantasy/leagues/1/join-code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.joinCode").value("ABCD2345"));
    }

    @Test
    void getJoinCode_noneSet_returnsNullField() throws Exception {
        when(service.getJoinCode(1L)).thenReturn(new JoinCodeDto(null));

        mockMvc.perform(get("/fantasy/leagues/1/join-code"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.joinCode").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void clearJoinCode_returns204() throws Exception {
        mockMvc.perform(delete("/fantasy/leagues/1/join-code"))
                .andExpect(status().isNoContent());

        verify(service).clearJoinCode(1L);
    }

    @Test
    void joinByCode_validRequest_returnsTeam() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(COMMISSIONER_ID.toString(), null));
        try {
            when(service.joinByCode(COMMISSIONER_ID, "ABCD2345", "My Team")).thenReturn(
                    new TeamInfoDto(UUID.randomUUID(), COMMISSIONER_ID, 1L, BigDecimal.ZERO, 0, 0, "My Team", "me"));

            mockMvc.perform(post("/fantasy/leagues/join")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\": \"ABCD2345\", \"teamName\": \"My Team\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.teamName").value("My Team"));
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void joinByCode_blankCode_returns400() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(COMMISSIONER_ID.toString(), null));
        try {
            mockMvc.perform(post("/fantasy/leagues/join")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\": \"\", \"teamName\": \"My Team\"}"))
                    .andExpect(status().isBadRequest());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    @Test
    void joinByCode_serviceRejects_passesThroughStatus() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(COMMISSIONER_ID.toString(), null));
        try {
            when(service.joinByCode(any(), any(), any()))
                    .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Invalid invite code"));

            mockMvc.perform(post("/fantasy/leagues/join")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"code\": \"BADCODE1\", \"teamName\": \"My Team\"}"))
                    .andExpect(status().isNotFound());
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
