package com.example.StartOrBenchAPI.stats.season;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import com.example.StartOrBenchAPI.stats.season.dto.NflPlayerSimplifiedStatsDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
}
