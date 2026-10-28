package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSeasonStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSimplifiedStatsDto;
import com.example.StartOrBenchAPI.stats.season.dto.SeasonFantasySummaryDto;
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
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NflPlayerSeasonStatsController.class)
@AutoConfigureMockMvc(addFilters = false)
class NflPlayerSeasonStatsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NflPlayerSeasonStatsRepository repo;

    @MockitoBean
    private NflPlayerSeasonStatsService service;

    @MockitoBean
    private JwtUtil jwtUtil;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @Test
    void playerSeasonStats_found_camelCaseKeysAndNullsStayNull() throws Exception {
        when(repo.getPlayerSeasonStats(PLAYER_ID, 2025)).thenReturn(Optional.of(StatsFixtures.season(PLAYER_ID, 2025,
                Map.of("passingYards", 4200, "fantasyPointsPpr", new BigDecimal("380.5")))));

        mockMvc.perform(get("/stats/2025/playerStats/" + PLAYER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.passingYards").value(4200))
                .andExpect(jsonPath("$.fantasyPointsPpr").value(380.5))
                .andExpect(jsonPath("$.passing_yards").doesNotExist())
                .andExpect(jsonPath("$.games").value(nullValue()))
                .andExpect(jsonPath("$.fgMade60Plus").value(nullValue()));
    }

    @Test
    void playerSeasonStats_notFound_returns404() throws Exception {
        when(repo.getPlayerSeasonStats(PLAYER_ID, 2025)).thenReturn(Optional.empty());

        mockMvc.perform(get("/stats/2025/playerStats/" + PLAYER_ID))
                .andExpect(status().isNotFound());
    }

    @Test
    void playerSimplifiedSeasonStats_nullsStayNull() throws Exception {
        NflPlayerSimplifiedStatsDto row = StatsFixtures.record(NflPlayerSimplifiedStatsDto.class,
                Map.of("playerId", PLAYER_ID, "season", 2025, "receptions", 88));
        when(repo.getPlayerSimplifiedSeasonStats(PLAYER_ID, 2025)).thenReturn(Optional.of(row));

        mockMvc.perform(get("/stats/2025/playerStats/simplified/" + PLAYER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.receptions").value(88))
                .andExpect(jsonPath("$.games").value(nullValue()))
                .andExpect(jsonPath("$.dakota").doesNotExist());
    }

    private static final String ROW = """
            {"player_id": "00000000-0000-0000-0000-000000000001", "season": 2025, "team": "KC", "games": 17,
             "fg_made_0_19": 1, "def_2pt_atts": null}""";

    @Test
    void postFinalStatsBatch_bindsSnakeCaseRows() throws Exception {
        when(service.upsertStats(anyList())).thenReturn(1);

        mockMvc.perform(post("/stats/season/final/batch").contentType(MediaType.APPLICATION_JSON).content("[" + ROW + "]"))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NflPlayerSeasonStatsDto>> rows = ArgumentCaptor.forClass(List.class);
        verify(service).upsertStats(rows.capture());
        NflPlayerSeasonStatsDto got = rows.getValue().get(0);
        assertThat(got.season()).isEqualTo(2025);
        assertThat(got.games()).isEqualTo(17);
        assertThat(got.fgMade0To19()).isEqualTo(1);
        assertThat(got.def2ptAtts()).isNull();
    }

    @Test
    void postFinalStatsBatch_emptyList_returns400() throws Exception {
        mockMvc.perform(post("/stats/season/final/batch").contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postFinalStatsBatch_missingKey_returns400() throws Exception {
        mockMvc.perform(post("/stats/season/final/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("[" + ROW.replace("\"season\": ", "\"ignored\": ") + "]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postFinalStatsBatch_integrityViolation_returns400() throws Exception {
        when(service.upsertStats(anyList())).thenThrow(new DataIntegrityViolationException("unknown player"));

        mockMvc.perform(post("/stats/season/final/batch").contentType(MediaType.APPLICATION_JSON).content("[" + ROW + "]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void seasonFantasySummaries_returnsPlayerAndDefenseRows() throws Exception {
        UUID player = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
        UUID def = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
        when(repo.seasonFantasySummaries()).thenReturn(List.of(
                new SeasonFantasySummaryDto(player, null, new BigDecimal("38.24"), new BigDecimal("76.48"),
                        new BigDecimal("30.1"), new BigDecimal("40.82")),
                new SeasonFantasySummaryDto(null, def, new BigDecimal("12.5"), new BigDecimal("25.0"), null, null)));

        mockMvc.perform(get("/stats/season/fantasySummaries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].playerId").value(player.toString()))
                .andExpect(jsonPath("$[0].defId").value(nullValue()))
                .andExpect(jsonPath("$[0].avgFantasyPoints").value(38.24))
                .andExpect(jsonPath("$[0].totalFantasyPoints").value(76.48))
                .andExpect(jsonPath("$[0].projectedPoints").value(30.1))
                .andExpect(jsonPath("$[0].previousWeekPoints").value(40.82))
                .andExpect(jsonPath("$[1].playerId").value(nullValue()))
                .andExpect(jsonPath("$[1].defId").value(def.toString()))
                .andExpect(jsonPath("$[1].projectedPoints").value(nullValue()));
    }
}
