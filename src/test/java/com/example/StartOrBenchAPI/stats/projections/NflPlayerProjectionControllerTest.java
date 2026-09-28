package com.example.StartOrBenchAPI.stats.projections;

import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NflPlayerProjectionController.class)
@AutoConfigureMockMvc(addFilters = false)
class NflPlayerProjectionControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private NflPlayerProjectionService service;
    @MockitoBean private JwtUtil jwtUtil;

    @Test
    void putBatch_validRows_returns200WithCount() throws Exception {
        when(service.upsertProjections(anyList())).thenReturn(2);

        mockMvc.perform(put("/stats/projections/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [
                                  {"playerId":"00000000-0000-0000-0000-000000000001","season":2026,"week":5,"projPoints":18.4},
                                  {"playerId":"00000000-0000-0000-0000-000000000002","season":2026,"week":4,"actualPoints":21.9}
                                ]
                                """))
                .andExpect(status().isOk())
                .andExpect(content().string("2"));
    }

    @Test
    void putBatch_emptyList_returns400() throws Exception {
        mockMvc.perform(put("/stats/projections/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void putBatch_rowMissingRequiredFields_returns400() throws Exception {
        mockMvc.perform(put("/stats/projections/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"season":2026,"week":5,"projPoints":18.4}]
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void putBatch_serviceRejectsRow_returns400() throws Exception {
        when(service.upsertProjections(anyList())).thenThrow(new IllegalArgumentException("bad row"));

        mockMvc.perform(put("/stats/projections/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                [{"playerId":"00000000-0000-0000-0000-000000000001","season":2026,"week":5}]
                                """))
                .andExpect(status().isBadRequest());
    }
}
