package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.stats.season.dto.NflTeamSeasonStatsDto;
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

@WebMvcTest(NflTeamSeasonStatsController.class)
@AutoConfigureMockMvc(addFilters = false)
class NflTeamSeasonStatsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NflTeamSeasonStatsService service;

    @MockitoBean
    private JwtUtil jwtUtil;

    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-0000000000aa");

    private static final String ROW = """
            {"team_id": "00000000-0000-0000-0000-0000000000aa", "season": 2025, "games": 17, "def_2pt_made": null}""";

    @Test
    void postFinalStatsBatch_bindsSnakeCaseRows() throws Exception {
        when(service.upsertStats(anyList())).thenReturn(1);

        mockMvc.perform(post("/stats/season/team/final/batch").contentType(MediaType.APPLICATION_JSON).content("[" + ROW + "]"))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NflTeamSeasonStatsDto>> rows = ArgumentCaptor.forClass(List.class);
        verify(service).upsertStats(rows.capture());
        NflTeamSeasonStatsDto got = rows.getValue().get(0);
        assertThat(got.teamId()).isEqualTo(TEAM_ID);
        assertThat(got.games()).isEqualTo(17);
        assertThat(got.def2ptMade()).isNull();
    }

    @Test
    void postFinalStatsBatch_emptyList_returns400() throws Exception {
        mockMvc.perform(post("/stats/season/team/final/batch").contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postFinalStatsBatch_missingKey_returns400() throws Exception {
        mockMvc.perform(post("/stats/season/team/final/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("[" + ROW.replace("\"team_id\": ", "\"ignored\": ") + "]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postFinalStatsBatch_integrityViolation_returns400() throws Exception {
        when(service.upsertStats(anyList())).thenThrow(new DataIntegrityViolationException("unknown team"));

        mockMvc.perform(post("/stats/season/team/final/batch").contentType(MediaType.APPLICATION_JSON).content("[" + ROW + "]"))
                .andExpect(status().isBadRequest());
    }
}
