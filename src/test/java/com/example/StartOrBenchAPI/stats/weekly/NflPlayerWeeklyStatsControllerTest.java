package com.example.StartOrBenchAPI.stats.weekly;

import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.any;
import com.example.StartOrBenchAPI.stats.weekly.dto.RecentWeeklyStatsDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerLivePointsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerPointsTrendDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyLiveStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerWeeklyStatsDto;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflWeeklyStatsSimplifiedDto;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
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
    private NflPlayerWeeklyStatsService service;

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
    void livePoints_found_returns200WithList() throws Exception {
        when(repo.getLivePoints(2026, 5)).thenReturn(
                List.of(new NflPlayerLivePointsDto(PLAYER_ID, new BigDecimal("9.4"))));

        mockMvc.perform(get("/stats/weekly/2026/5/live-points"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].playerId").value(PLAYER_ID.toString()))
                .andExpect(jsonPath("$[0].fantasyPointsPpr").value(9.4));
    }

    @Test
    void livePoints_none_returns204() throws Exception {
        when(repo.getLivePoints(2026, 99)).thenReturn(List.of());

        mockMvc.perform(get("/stats/weekly/2026/99/live-points")).andExpect(status().isNoContent());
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
                new BigDecimal("31.2"), new BigDecimal("20.5"), new BigDecimal("102.5"), new BigDecimal("18.0"), null);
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

    private static final String ROW = """
            {"player_id": "00000000-0000-0000-0000-000000000001", "season": 2026, "week": 6, "team": "LAR",
             "passing_2pt_conversions": 1, "fg_made_60_": 2, "passing_epa": 0.42, "completions": null}""";

    @Test
    void postFinalStatsBatch_bindsSnakeCaseRows() throws Exception {
        when(service.upsertStats(anyList())).thenReturn(1);

        mockMvc.perform(post("/stats/weekly/final/batch").contentType(MediaType.APPLICATION_JSON).content("[" + ROW + "]"))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NflPlayerWeeklyStatsDto>> rows = ArgumentCaptor.forClass(List.class);
        verify(service).upsertStats(rows.capture());
        NflPlayerWeeklyStatsDto got = rows.getValue().get(0);
        assertThat(got.playerId()).isEqualTo(PLAYER_ID);
        assertThat(got.team()).isEqualTo("LAR");
        assertThat(got.passing2ptConversions()).isEqualTo(1);
        assertThat(got.fgMade60Plus()).isEqualTo(2);
        assertThat(got.passingEpa()).isEqualByComparingTo("0.42");
        assertThat(got.completions()).isNull();
    }

    @Test
    void postFinalStatsBatch_emptyList_returns400() throws Exception {
        mockMvc.perform(post("/stats/weekly/final/batch").contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postFinalStatsBatch_missingKey_returns400() throws Exception {
        mockMvc.perform(post("/stats/weekly/final/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("[" + ROW.replace("\"season\": ", "\"ignored\": ") + "]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postFinalStatsBatch_integrityViolation_returns400() throws Exception {
        when(service.upsertStats(anyList())).thenThrow(new DataIntegrityViolationException("unknown player"));

        mockMvc.perform(post("/stats/weekly/final/batch").contentType(MediaType.APPLICATION_JSON).content("[" + ROW + "]"))
                .andExpect(status().isBadRequest());
    }

    // what the pipeline's stat_line builds from a Sleeper line, after linking
    private static final String LIVE_ROW = """
            {"player_id": "00000000-0000-0000-0000-000000000001", "season": 2026, "week": 7, "completions": 22,
             "attempts": 31, "passing_yards": 288, "passing_tds": 2, "passing_interceptions": 0, "carries": 3,
             "rushing_yards": 11, "rushing_tds": 0, "receptions": 0, "targets": 0, "receiving_yards": 0,
             "receiving_tds": 0, "fumbles_lost_total": 0, "fg_made": 0, "fg_att": 0, "fg_missed": 0, "pat_made": 0,
             "pat_att": 0, "fantasy_points_ppr": 20.62}""";

    @Test
    void postLiveStatsBatch_bindsTheLivePayloadAndSkipsTheFinalUpsert() throws Exception {
        when(service.upsertLiveStats(anyList())).thenReturn(1);

        mockMvc.perform(post("/stats/weekly/live/batch").contentType(MediaType.APPLICATION_JSON).content("[" + LIVE_ROW + "]"))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NflPlayerWeeklyLiveStatsDto>> rows = ArgumentCaptor.forClass(List.class);
        verify(service).upsertLiveStats(rows.capture());
        verify(service, never()).upsertStats(anyList());
        NflPlayerWeeklyLiveStatsDto got = rows.getValue().get(0);
        assertThat(got.week()).isEqualTo(7);
        assertThat(got.passingYards()).isEqualTo(288);
        assertThat(got.fumblesLostTotal()).isZero();
        assertThat(got.fantasyPointsPpr()).isEqualByComparingTo("20.62");
    }

    @Test
    void postLiveStatsBatch_missingWeek_returns400() throws Exception {
        mockMvc.perform(post("/stats/weekly/live/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("[" + LIVE_ROW.replace("\"week\": ", "\"ignored\": ") + "]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    // ---- GET /stats/weekly/{season}/recent ----

    private static RecentWeeklyStatsDto recentRow(UUID id, int week, String position, String name) {
        return new RecentWeeklyStatsDto(
                StatsFixtures.weekly(id, 2026, week, Map.of("team", "KC", "opponentTeam", "LV", "receivingYards", 88,
                        "targetShare", new BigDecimal("0.25"))),
                position, name);
    }

    @Test
    void recentWeeklyStats_found_returnsFlatRowsWithPositionAndName() throws Exception {
        when(repo.getRecentPlayerWeeklyStats(2026, 1, 5, null)).thenReturn(List.of(
                recentRow(PLAYER_ID, 5, "WR", "Test Receiver"),
                recentRow(UUID.fromString("00000000-0000-0000-0000-000000000002"), 5, "QB", "Test Passer")));

        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "6"))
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
    void recentWeeklyStats_windowIsFiveWeeksBeforeTheTargetWeekByDefault() throws Exception {
        when(repo.getRecentPlayerWeeklyStats(2026, 1, 5, null)).thenReturn(List.of(recentRow(PLAYER_ID, 5, "WR", "A")));
        when(repo.getRecentPlayerWeeklyStats(2026, 9, 13, null)).thenReturn(List.of(recentRow(PLAYER_ID, 13, "WR", "A")));

        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "6")).andExpect(status().isOk());
        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "14")).andExpect(status().isOk());
        verify(repo).getRecentPlayerWeeklyStats(2026, 1, 5, null);
        verify(repo).getRecentPlayerWeeklyStats(2026, 9, 13, null);
    }

    @Test
    void recentWeeklyStats_earlySeasonWindowClampsToWeekOneAndNeverGoesNegative() throws Exception {
        when(repo.getRecentPlayerWeeklyStats(2026, 1, 2, null)).thenReturn(List.of(recentRow(PLAYER_ID, 2, "WR", "A")));

        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "3")).andExpect(status().isOk());
        verify(repo).getRecentPlayerWeeklyStats(2026, 1, 2, null);
    }

    @Test
    void recentWeeklyStats_weeksParamAndPositionArePassedThrough() throws Exception {
        when(repo.getRecentPlayerWeeklyStats(2026, 4, 7, "WR")).thenReturn(List.of(recentRow(PLAYER_ID, 7, "WR", "A")));

        mockMvc.perform(get("/stats/weekly/2026/recent")
                        .param("beforeWeek", "8").param("weeks", "4").param("position", "wr"))
                .andExpect(status().isOk());
        verify(repo).getRecentPlayerWeeklyStats(2026, 4, 7, "WR");
    }

    @Test
    void recentWeeklyStats_noRows_returns204() throws Exception {
        when(repo.getRecentPlayerWeeklyStats(2026, 1, 0, null)).thenReturn(List.of());

        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "1")).andExpect(status().isNoContent());
    }

    @Test
    void recentWeeklyStats_invalidInput_returns400AndNeverQueries() throws Exception {
        mockMvc.perform(get("/stats/weekly/2026/recent")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "0")).andExpect(status().isBadRequest());
        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "6").param("weeks", "0"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "6").param("weeks", "9"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "6").param("position", "xyz"))
                .andExpect(status().isBadRequest());
        verify(repo, never()).getRecentPlayerWeeklyStats(anyInt(), anyInt(), anyInt(), any());
    }

    @Test
    void recentWeeklyStats_weeksAtTheCapIsAccepted() throws Exception {
        when(repo.getRecentPlayerWeeklyStats(2026, 2, 9, null)).thenReturn(List.of(recentRow(PLAYER_ID, 9, "WR", "A")));

        mockMvc.perform(get("/stats/weekly/2026/recent").param("beforeWeek", "10").param("weeks", "8"))
                .andExpect(status().isOk());
    }

    @Test
    void recentRoute_doesNotShadowTheExistingPerPlayerAndTopFiveRoutes() throws Exception {
        when(repo.topFivePerformers(6)).thenReturn(List.of(simple()));
        when(repo.getPlayerFullWeeklyStats(6, PLAYER_ID)).thenReturn(java.util.Optional.of(StatsFixtures.weekly(PLAYER_ID, 2026, 6)));

        mockMvc.perform(get("/stats/weekly/6/top_five")).andExpect(status().isOk());
        mockMvc.perform(get("/stats/weekly/6/" + PLAYER_ID)).andExpect(status().isOk())
                .andExpect(jsonPath("$.week").value(6));
        verify(repo, never()).getRecentPlayerWeeklyStats(anyInt(), anyInt(), anyInt(), any());
    }

    @Test
    void trendRecent_whichMatchesTwoPatterns_isAClientErrorNotAServerError() throws Exception {
        int status = mockMvc.perform(get("/stats/weekly/trend/recent").param("beforeWeek", "6"))
                .andReturn().getResponse().getStatus();

        assertThat(status).as("GET /stats/weekly/trend/recent").isBetween(400, 499);
    }
}
