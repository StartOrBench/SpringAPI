package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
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

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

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

    private FantasyLeagueDto sampleLeague() {
        return new FantasyLeagueDto(1L, null, null, 2024, "Test League", 15, 10, null, null, NOW, NOW);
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
}
