package com.example.StartOrBenchAPI.mlservice;

import com.example.StartOrBenchAPI.mlservice.dto.MlRecentWeeklyStatsDto;
import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Request handling of the ML-service-only reads. The SERVICE-role restriction is checked in SecurityConfigTest. */
@WebMvcTest(MlServiceController.class)
@AutoConfigureMockMvc(addFilters = false)
class MlServiceControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private MlServiceRepository repo;

    @MockitoBean
    private JwtUtil jwtUtil;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final String RECENT = "/ml-service/stats/weekly/2026/recent";

    private static MlRecentWeeklyStatsDto row(UUID id, int week, String position, String name) {
        return new MlRecentWeeklyStatsDto(
                StatsFixtures.weekly(id, 2026, week, Map.of("team", "KC", "opponentTeam", "LV", "receivingYards", 88,
                        "targetShare", new BigDecimal("0.25"))),
                position, name);
    }

    @Test
    void recent_found_returnsFlatRowsWithPositionAndName() throws Exception {
        when(repo.findRecentWeeklyStats(2026, 1, 5, null)).thenReturn(List.of(
                row(PLAYER_ID, 5, "WR", "Test Receiver"),
                row(UUID.fromString("00000000-0000-0000-0000-000000000002"), 5, "QB", "Test Passer")));

        mockMvc.perform(get(RECENT).param("beforeWeek", "6"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].playerId").value(PLAYER_ID.toString()))
                .andExpect(jsonPath("$[0].week").value(5))
                .andExpect(jsonPath("$[0].opponentTeam").value("LV"))
                .andExpect(jsonPath("$[0].receivingYards").value(88))
                .andExpect(jsonPath("$[0].targetShare").value(0.25))
                .andExpect(jsonPath("$[0].position").value("WR"))
                .andExpect(jsonPath("$[0].fullName").value("Test Receiver"))
                .andExpect(jsonPath("$[0].stats").doesNotExist())
                .andExpect(jsonPath("$[1].position").value("QB"));
    }

    @Test
    void recent_windowIsFiveWeeksBeforeTheTargetWeekByDefault() throws Exception {
        when(repo.findRecentWeeklyStats(2026, 1, 5, null)).thenReturn(List.of(row(PLAYER_ID, 5, "WR", "A")));
        when(repo.findRecentWeeklyStats(2026, 9, 13, null)).thenReturn(List.of(row(PLAYER_ID, 13, "WR", "A")));

        mockMvc.perform(get(RECENT).param("beforeWeek", "6")).andExpect(status().isOk());
        mockMvc.perform(get(RECENT).param("beforeWeek", "14")).andExpect(status().isOk());
        verify(repo).findRecentWeeklyStats(2026, 1, 5, null);
        verify(repo).findRecentWeeklyStats(2026, 9, 13, null);
    }

    @Test
    void recent_earlySeasonWindowClampsToWeekOneAndNeverGoesNegative() throws Exception {
        when(repo.findRecentWeeklyStats(2026, 1, 2, null)).thenReturn(List.of(row(PLAYER_ID, 2, "WR", "A")));

        mockMvc.perform(get(RECENT).param("beforeWeek", "3")).andExpect(status().isOk());
        verify(repo).findRecentWeeklyStats(2026, 1, 2, null);
    }

    @Test
    void recent_weeksAndPositionArePassedThrough_positionUppercased() throws Exception {
        when(repo.findRecentWeeklyStats(2026, 4, 7, "WR")).thenReturn(List.of(row(PLAYER_ID, 7, "WR", "A")));

        mockMvc.perform(get(RECENT).param("beforeWeek", "8").param("weeks", "4").param("position", "wr"))
                .andExpect(status().isOk());
        verify(repo).findRecentWeeklyStats(2026, 4, 7, "WR");
    }

    @Test
    void recent_windowIncludingTheTargetWeek_beforeWeekWeekPlusOne_weeksSix() throws Exception {
        // the notebook asks beforeWeek=WEEK+1, weeks=6 to get WEEK-5..WEEK; week 18 means beforeWeek=19
        when(repo.findRecentWeeklyStats(2026, 13, 18, "WR")).thenReturn(List.of(row(PLAYER_ID, 18, "WR", "A")));

        mockMvc.perform(get(RECENT).param("beforeWeek", "19").param("weeks", "6").param("position", "WR"))
                .andExpect(status().isOk());
        verify(repo).findRecentWeeklyStats(2026, 13, 18, "WR");
    }

    @Test
    void recent_noRows_returns204() throws Exception {
        when(repo.findRecentWeeklyStats(2026, 1, 0, null)).thenReturn(List.of());

        mockMvc.perform(get(RECENT).param("beforeWeek", "1")).andExpect(status().isNoContent());
    }

    @Test
    void recent_invalidInput_returns400AndNeverQueries() throws Exception {
        mockMvc.perform(get(RECENT)).andExpect(status().isBadRequest());
        mockMvc.perform(get(RECENT).param("beforeWeek", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get(RECENT).param("beforeWeek", "6").param("weeks", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get(RECENT).param("beforeWeek", "6").param("weeks", "9")).andExpect(status().isBadRequest());
        mockMvc.perform(get(RECENT).param("beforeWeek", "6").param("position", "xyz")).andExpect(status().isBadRequest());
        verify(repo, never()).findRecentWeeklyStats(anyInt(), anyInt(), anyInt(), any());
    }

    @Test
    void recent_weeksAtTheCapIsAccepted() throws Exception {
        when(repo.findRecentWeeklyStats(2026, 2, 9, null)).thenReturn(List.of(row(PLAYER_ID, 9, "WR", "A")));

        mockMvc.perform(get(RECENT).param("beforeWeek", "10").param("weeks", "8")).andExpect(status().isOk());
    }

    @Test
    void scoreboardByWeek_found_returns200WithGamesInRepositoryOrder() throws Exception {
        when(repo.findScoreboardByWeek(2026, 5)).thenReturn(List.of(
                new NflScoresDto(1L, 2026, 5, OffsetDateTime.parse("2026-10-08T00:15Z"), "pre", "STATUS_SCHEDULED", 0,
                        "15:00", "CLE", 0, "PIT", 0),
                new NflScoresDto(2L, 2026, 5, OffsetDateTime.parse("2026-10-11T17:00Z"), "pre", "STATUS_SCHEDULED", 0,
                        "15:00", "KC", 0, "LV", 0)));

        mockMvc.perform(get("/ml-service/scoreboard/2026/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].gameid").value(1))
                .andExpect(jsonPath("$[0].home_team").value("CLE"))
                .andExpect(jsonPath("$[1].away_team").value("LV"));
    }

    @Test
    void scoreboardByWeek_none_returns204() throws Exception {
        when(repo.findScoreboardByWeek(2026, 18)).thenReturn(List.of());

        mockMvc.perform(get("/ml-service/scoreboard/2026/18")).andExpect(status().isNoContent());
    }
}
