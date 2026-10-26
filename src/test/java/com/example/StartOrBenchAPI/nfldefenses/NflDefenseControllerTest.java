package com.example.StartOrBenchAPI.nfldefenses;

import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseDto;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseFantasyStatsDto;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseWeeklyStatsDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NflDefenseController.class)
@AutoConfigureMockMvc(addFilters = false)
class NflDefenseControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private NflDefenseRepository repo;
    @MockitoBean private JwtUtil jwtUtil;

    private static final UUID DEF = UUID.fromString("00000000-0000-0000-0000-0000000000d1");

    private NflDefenseDto kc() {
        return new NflDefenseDto(DEF, "KC", "Kansas City Chiefs");
    }

    @Test
    void getAll_returns200WithList() throws Exception {
        when(repo.findAll()).thenReturn(List.of(kc()));

        mockMvc.perform(get("/defenses"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].defId").value(DEF.toString()))
                .andExpect(jsonPath("$[0].teamAbbr").value("KC"))
                .andExpect(jsonPath("$[0].teamName").value("Kansas City Chiefs"));
    }

    @Test
    void getAll_none_returns204() throws Exception {
        when(repo.findAll()).thenReturn(List.of());

        mockMvc.perform(get("/defenses")).andExpect(status().isNoContent());
    }

    @Test
    void getByTeamAbbr_uppercasesBeforeLookup() throws Exception {
        when(repo.findByTeamAbbr("KC")).thenReturn(Optional.of(kc()));

        mockMvc.perform(get("/defenses/kc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamAbbr").value("KC"));
    }

    @Test
    void getByTeamAbbr_unknown_returns404() throws Exception {
        when(repo.findByTeamAbbr("ZZZ")).thenReturn(Optional.empty());

        mockMvc.perform(get("/defenses/zzz")).andExpect(status().isNotFound());
    }

    @Test
    void weeklyStats_found_returnsStatLine() throws Exception {
        when(repo.findWeeklyStats("KC", 2025, 3)).thenReturn(Optional.of(new NflDefenseWeeklyStatsDto(
                DEF, "KC", "Kansas City Chiefs", 2025, 3, "NYG", new BigDecimal("2.0"), 14, 5, 2, 31, 6, 4, 1, 1, 0, 0, 0, 0, 0, 0, 0)));

        mockMvc.perform(get("/defenses/kc/weekly/2025/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamAbbr").value("KC"))
                .andExpect(jsonPath("$.week").value(3))
                .andExpect(jsonPath("$.opponentTeam").value("NYG"))
                .andExpect(jsonPath("$.sacks").value(2.0))
                .andExpect(jsonPath("$.interceptions").value(2))
                .andExpect(jsonPath("$.fumbleRecoveries").value(1));
    }

    @Test
    void weeklyStats_nothingForThatWeek_returns404() throws Exception {
        when(repo.findWeeklyStats("KC", 2025, 99)).thenReturn(Optional.empty());

        mockMvc.perform(get("/defenses/KC/weekly/2025/99")).andExpect(status().isNotFound());
    }

    @Test
    void weeklyStats_nonNumericSeason_returns400() throws Exception {
        mockMvc.perform(get("/defenses/KC/weekly/abc/3")).andExpect(status().isBadRequest());
    }

    @Test
    void fantasyStats_uppercasesTeamAndReturnsTheSleeperLine() throws Exception {
        NflDefenseFantasyStatsDto line = StatsFixtures.record(NflDefenseFantasyStatsDto.class, Map.of(
                "teamAbbr", "SEA", "defId", DEF, "season", 2026, "week", 6, "opponentTeam", "DEN",
                "pointsAllowed", 17, "yardsAllowed", 168, "sacks", new BigDecimal("2.0"), "fantasyPointsPpr", new BigDecimal("3.0")));
        when(repo.findFantasyStats("SEA", 2026, 6)).thenReturn(Optional.of(line));

        mockMvc.perform(get("/defenses/sea/fantasy/2026/6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamAbbr").value("SEA"))
                .andExpect(jsonPath("$.pointsAllowed").value(17))
                .andExpect(jsonPath("$.yardsAllowed").value(168))
                .andExpect(jsonPath("$.fantasyPointsPpr").value(3.0))
                .andExpect(jsonPath("$.interceptions").value(nullValue()))
                .andExpect(jsonPath("$.points_allowed").doesNotExist());
    }

    @Test
    void fantasyStats_noRow_returns404() throws Exception {
        when(repo.findFantasyStats("SEA", 2025, 6)).thenReturn(Optional.empty());

        mockMvc.perform(get("/defenses/SEA/fantasy/2025/6"))
                .andExpect(status().isNotFound());
    }

    @Test
    void allFantasyStats_found_returns200WithList() throws Exception {
        NflDefenseFantasyStatsDto line = StatsFixtures.record(NflDefenseFantasyStatsDto.class, Map.of(
                "teamAbbr", "SEA", "defId", DEF, "season", 2026, "week", 6, "opponentTeam", "DEN",
                "pointsAllowed", 17, "yardsAllowed", 168, "sacks", new BigDecimal("2.0"), "fantasyPointsPpr", new BigDecimal("3.0")));
        when(repo.findAllFantasyStats(2026, 6)).thenReturn(List.of(line));

        mockMvc.perform(get("/defenses/fantasy/2026/6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].teamAbbr").value("SEA"))
                .andExpect(jsonPath("$[0].fantasyPointsPpr").value(3.0));
    }

    @Test
    void allFantasyStats_none_returns204() throws Exception {
        when(repo.findAllFantasyStats(2026, 99)).thenReturn(List.of());

        mockMvc.perform(get("/defenses/fantasy/2026/99")).andExpect(status().isNoContent());
    }
}
