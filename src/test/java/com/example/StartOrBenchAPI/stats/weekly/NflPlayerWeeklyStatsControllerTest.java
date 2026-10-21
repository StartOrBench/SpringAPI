package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerPointsTrendDto;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsSimplifiedDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NflPlayerWeeklyStatsController.class)
@AutoConfigureMockMvc(addFilters = false)
class NflPlayerWeeklyStatsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NflPlayerWeeklyStatsRepository repo;

    @MockitoBean
    private JwtUtil jwtUtil;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");


    @Test
    void allWeeklyPlayerStats_found_returns200WithList() throws Exception {
        when(repo.getAllPlayerWeeklyStats(2026, 5)).thenReturn(List.of(StatsFixtures.weekly(PLAYER_ID, 2026, 5)));

        mockMvc.perform(get("/stats/weekly/2026/5/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].playerId").value(PLAYER_ID.toString()))
                .andExpect(jsonPath("$[0].season").value(2026))
                .andExpect(jsonPath("$[0].week").value(5));
    }

    @Test
    void allWeeklyPlayerStats_camelCaseKeysAndNullsStayNull() throws Exception {
        NflPlayerWeeklyStatsDto row = StatsFixtures.weekly(PLAYER_ID, 2026, 5,
                Map.of("passingYards", 300, "fantasyPointsPpr", new BigDecimal("24.4")));
        when(repo.getAllPlayerWeeklyStats(2026, 5)).thenReturn(List.of(row));

        mockMvc.perform(get("/stats/weekly/2026/5/all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].passingYards").value(300))
                .andExpect(jsonPath("$[0].fantasyPointsPpr").value(24.4))
                .andExpect(jsonPath("$[0].passing_yards").doesNotExist())
                .andExpect(jsonPath("$[0].fgMade60Plus").value(nullValue()))
                .andExpect(jsonPath("$[0].completions").value(nullValue()));
    }

    @Test
    void allWeeklyPlayerStats_noneFound_returns204() throws Exception {
        when(repo.getAllPlayerWeeklyStats(2026, 99)).thenReturn(List.of());

        mockMvc.perform(get("/stats/weekly/2026/99/all"))
                .andExpect(status().isNoContent());
    }

    @Test
    void playerPointsTrend_withRows_returns200InWeekOrder() throws Exception {
        when(repo.getPlayerPointsTrend(PLAYER_ID)).thenReturn(List.of(
                new NflPlayerPointsTrendDto(2024, 1, "BAL", new BigDecimal("18.40"), new BigDecimal("22.40")),
                new NflPlayerPointsTrendDto(2024, 2, "CIN", new BigDecimal("9.10"), new BigDecimal("12.10"))
        ));

        mockMvc.perform(get("/stats/weekly/trend/" + PLAYER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].week").value(1))
                .andExpect(jsonPath("$[0].season").value(2024))
                .andExpect(jsonPath("$[0].opponentTeam").value("BAL"))
                .andExpect(jsonPath("$[0].fantasyPointsPpr").value(22.40))
                .andExpect(jsonPath("$[1].week").value(2))
                .andExpect(jsonPath("$[1].fantasyPoints").value(9.10));
    }

    @Test
    void playerPointsTrend_noRows_returns204() throws Exception {
        when(repo.getPlayerPointsTrend(PLAYER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/stats/weekly/trend/" + PLAYER_ID))
                .andExpect(status().isNoContent());
    }

    @Test
    void playerPointsTrend_nullPointColumns_serializeAsNull() throws Exception {
        // A player who was active but recorded no stat line leaves both point
        // columns empty; the series still carries the week so a gap is visible.
        when(repo.getPlayerPointsTrend(PLAYER_ID)).thenReturn(List.of(
                new NflPlayerPointsTrendDto(2024, 3, "KC", null, null)
        ));

        mockMvc.perform(get("/stats/weekly/trend/" + PLAYER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].week").value(3))
                .andExpect(jsonPath("$[0].fantasyPoints").doesNotExist())
                .andExpect(jsonPath("$[0].fantasyPointsPpr").doesNotExist());
    }

    private NflWeeklyStatsSimplifiedDto simple() {
        return new NflWeeklyStatsSimplifiedDto(PLAYER_ID, "Pat Mahomes", "QB", "Kansas City Chiefs",
                new BigDecimal("31.2"), new BigDecimal("20.5"), new BigDecimal("102.5"), new BigDecimal("18.0"));
    }

    @Test
    void highestByPosition_found_returns200AndUsesDefaultPaging() throws Exception {
        when(repo.getPlayerWeeklyStatsByPosition(2026, 5, "QB", 0, 25)).thenReturn(List.of(simple()));

        mockMvc.perform(get("/stats/weekly/2026/5/highest/qb"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].fullName").value("Pat Mahomes"));
    }

    @Test
    void highestByPosition_passesPageAndSize() throws Exception {
        when(repo.getPlayerWeeklyStatsByPosition(2026, 5, "WR", 2, 10)).thenReturn(List.of(simple()));

        mockMvc.perform(get("/stats/weekly/2026/5/highest/WR?page=2&size=10"))
                .andExpect(status().isOk());
    }

    @Test
    void highestByPosition_noneFound_returns204() throws Exception {
        when(repo.getPlayerWeeklyStatsByPosition(2026, 5, "TE", 0, 25)).thenReturn(List.of());

        mockMvc.perform(get("/stats/weekly/2026/5/highest/TE"))
                .andExpect(status().isNoContent());
    }

    @Test
    void highestByPosition_unknownPosition_returns400() throws Exception {
        mockMvc.perform(get("/stats/weekly/2026/5/highest/XYZ"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void highestByPosition_badPaging_returns400() throws Exception {
        when(repo.getPlayerWeeklyStatsByPosition(2026, 5, "QB", -1, 25))
                .thenThrow(new IllegalArgumentException("Page must be >= 0"));

        mockMvc.perform(get("/stats/weekly/2026/5/highest/QB?page=-1"))
                .andExpect(status().isBadRequest());
    }
}
