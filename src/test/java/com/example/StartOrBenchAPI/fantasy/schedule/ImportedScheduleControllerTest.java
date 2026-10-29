package com.example.StartOrBenchAPI.fantasy.schedule;

import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(ImportedScheduleController.class)
@AutoConfigureMockMvc(addFilters = false)
class ImportedScheduleControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private ImportedScheduleService service;
    @MockitoBean private JwtUtil jwtUtil;

    @Test
    void postPairings_validRows_returns200WithInsertedCount() throws Exception {
        when(service.replacePairings(anyList())).thenReturn(2);

        mockMvc.perform(post("/fantasy/schedule/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  {"league_id":665,"season":2026,"week":8,
                                   "home":"00000000-0000-0000-0000-000000000001","away":"00000000-0000-0000-0000-000000000002"},
                                  {"leagueId":665,"season":2026,"week":8,"home":"00000000-0000-0000-0000-000000000003"}
                                ]
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string("2"));
    }

    @Test
    void postPairings_emptyList_returns400() throws Exception {
        mockMvc.perform(post("/fantasy/schedule/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postPairings_weekOutOfRange_returns400() throws Exception {
        mockMvc.perform(post("/fantasy/schedule/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"league_id":665,"season":2026,"week":19,"home":"00000000-0000-0000-0000-000000000001"}]
                                """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postPairings_serviceRejectsBatch_returns400() throws Exception {
        when(service.replacePairings(anyList())).thenThrow(new IllegalArgumentException("native league"));

        mockMvc.perform(post("/fantasy/schedule/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"league_id":1,"season":2026,"week":8,"home":"00000000-0000-0000-0000-000000000001"}]
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void putMatchups_validRows_returns200WithUpdatedCount() throws Exception {
        when(service.updateMatchups(anyList())).thenReturn(2);

        mockMvc.perform(put("/fantasy/schedule/matchups/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  {"matchup_id":41,"home_points":88.4,"away_points":102.1},
                                  {"matchupId":42,"homeProjected":118.2,"awayProjected":109.9,"result":"H"}
                                ]
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string("2"));
    }

    @Test
    void putMatchups_missingMatchupId_returns400() throws Exception {
        mockMvc.perform(put("/fantasy/schedule/matchups/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"home_points":88.4}]
                                """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void putMatchups_unknownResult_returns400() throws Exception {
        mockMvc.perform(put("/fantasy/schedule/matchups/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"matchup_id":41,"result":"W"}]
                                """))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void putMatchups_serviceRejectsRow_returns400() throws Exception {
        when(service.updateMatchups(anyList())).thenThrow(new IllegalArgumentException("empty row"));

        mockMvc.perform(put("/fantasy/schedule/matchups/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"matchup_id":41}]
                                """))
                .andExpect(status().isBadRequest());
    }
}
