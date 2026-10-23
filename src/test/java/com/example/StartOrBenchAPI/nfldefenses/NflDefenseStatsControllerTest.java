package com.example.StartOrBenchAPI.nfldefenses;

import com.example.StartOrBenchAPI.nfldefenses.dto.NflDefenseLiveStatsDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NflDefenseStatsController.class)
@AutoConfigureMockMvc(addFilters = false)
class NflDefenseStatsControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private NflDefenseService service;
    @MockitoBean private JwtUtil jwtUtil;

    private static final UUID SEA = UUID.fromString("00000000-0000-0000-0000-0000000000d2");

    // the pipeline's dst_line for the Seattle 2026 week 6 sample, after linking
    private static final String ROW = """
            {"def_id": "00000000-0000-0000-0000-0000000000d2", "season": 2026, "week": 6, "opponent_team": "DEN",
             "points_allowed": 17, "yards_allowed": 168, "sacks": 2.0, "sack_yards": 13, "qb_hits": 4,
             "interceptions": 0, "fumbles_forced": 0, "fumble_recoveries": 0, "def_tds": 0, "special_teams_tds": 0,
             "safeties": 0, "blocked_kicks": 0, "fantasy_points_ppr": 3.0}""";

    @Test
    void postLiveStatsBatch_bindsTheDstLine() throws Exception {
        when(service.upsertLiveStats(anyList())).thenReturn(1);

        mockMvc.perform(post("/stats/weekly/defense/live/batch").contentType(MediaType.APPLICATION_JSON).content("[" + ROW + "]"))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NflDefenseLiveStatsDto>> rows = ArgumentCaptor.forClass(List.class);
        verify(service).upsertLiveStats(rows.capture());
        NflDefenseLiveStatsDto got = rows.getValue().get(0);
        assertThat(got.defId()).isEqualTo(SEA);
        assertThat(got.opponentTeam()).isEqualTo("DEN");
        assertThat(got.pointsAllowed()).isEqualTo(17);
        assertThat(got.sacks()).isEqualByComparingTo("2.0");
        assertThat(got.fantasyPointsPpr()).isEqualByComparingTo("3.0");
    }

    @Test
    void postLiveStatsBatch_emptyList_returns400() throws Exception {
        mockMvc.perform(post("/stats/weekly/defense/live/batch").contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postLiveStatsBatch_missingDefId_returns400() throws Exception {
        mockMvc.perform(post("/stats/weekly/defense/live/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("[" + ROW.replace("\"def_id\": ", "\"ignored\": ") + "]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postLiveStatsBatch_unknownDefense_returns400() throws Exception {
        when(service.upsertLiveStats(anyList())).thenThrow(new DataIntegrityViolationException("unknown def_id"));

        mockMvc.perform(post("/stats/weekly/defense/live/batch").contentType(MediaType.APPLICATION_JSON).content("[" + ROW + "]"))
                .andExpect(status().isBadRequest());
    }
}
