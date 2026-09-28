package com.example.StartOrBenchAPI.stats.weekly;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.stats.weekly.dto.NflPlayerPointsTrendDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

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

    private static final UUID PLAYER_ID = UUID.fromString("11111111-2222-3333-4444-555555555555");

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
}
