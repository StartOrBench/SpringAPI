package com.example.StartOrBenchAPI.nflscores;

import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.anyInt;
import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NflScoresController.class)
@AutoConfigureMockMvc(addFilters = false)
class NflScoresControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NflScoresService service;

    @MockitoBean
    private NflScoresRepository repo;

    @MockitoBean
    private JwtUtil jwtUtil;

    // PIT @ CLE from tests/fixtures/nfl/scoreboard-2.json in etl_pipeline, as the pipeline sends it
    private static final String GAME = """
            {"gameid": 401872964, "season": 2026, "week": 4, "game_datetime": "2026-10-02T00:15Z",
             "game_state": "in", "game_status": "STATUS_IN_PROGRESS", "period": 4, "gameclock": "14:11",
             "home_team": "CLE", "home_score": 21, "away_team": "PIT", "away_score": 16}""";

    @Test
    void postScoreboardBatch_bindsEspnShapedGame() throws Exception {
        when(service.upsertScoreboard(anyList())).thenReturn(1);

        mockMvc.perform(post("/nfl/scoreboard/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[" + GAME + "]"))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));

        verify(service).upsertScoreboard(List.of(new NflScoresDto(401872964L, 2026, 4,
                OffsetDateTime.parse("2026-10-02T00:15Z"), "in", "STATUS_IN_PROGRESS", 4, "14:11",
                "CLE", 21, "PIT", 16)));
    }

    @Test
    void postScoreboardBatch_emptyList_returns400() throws Exception {
        mockMvc.perform(post("/nfl/scoreboard/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postScoreboardBatch_missingScore_returns400() throws Exception {
        mockMvc.perform(post("/nfl/scoreboard/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[" + GAME.replace("\"home_score\": 21, ", "") + "]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postScoreboardBatch_teamTooLong_returns400() throws Exception {
        mockMvc.perform(post("/nfl/scoreboard/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[" + GAME.replace("\"CLE\"", "\"CLEV\"") + "]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postScoreboardBatch_integrityViolation_returns400() throws Exception {
        when(service.upsertScoreboard(anyList())).thenThrow(new DataIntegrityViolationException("bad row"));

        mockMvc.perform(post("/nfl/scoreboard/batch")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("[" + GAME + "]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getToday_found_returns200WithList() throws Exception {
        when(repo.findToday()).thenReturn(List.of(new NflScoresDto(401872964L, 2026, 4,
                OffsetDateTime.parse("2026-10-02T00:15Z"), "in", "STATUS_IN_PROGRESS", 4, "14:11",
                "CLE", 21, "PIT", 16)));

        mockMvc.perform(get("/nfl/scoreboard/today"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].gameid").value(401872964))
                .andExpect(jsonPath("$[0].home_team").value("CLE"))
                .andExpect(jsonPath("$[0].away_score").value(16));
    }

    @Test
    void getToday_none_returns204() throws Exception {
        when(repo.findToday()).thenReturn(List.of());

        mockMvc.perform(get("/nfl/scoreboard/today")).andExpect(status().isNoContent());
    }

    @Test
    void getByWeek_found_returns200WithGamesInRepositoryOrder() throws Exception {
        when(repo.findByWeek(2026, 5)).thenReturn(List.of(
                new NflScoresDto(1L, 2026, 5, OffsetDateTime.parse("2026-10-08T00:15Z"), "pre", "STATUS_SCHEDULED", 0,
                        "15:00", "CLE", 0, "PIT", 0),
                new NflScoresDto(2L, 2026, 5, OffsetDateTime.parse("2026-10-11T17:00Z"), "pre", "STATUS_SCHEDULED", 0,
                        "15:00", "KC", 0, "LV", 0)));

        mockMvc.perform(get("/nfl/scoreboard/2026/5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].gameid").value(1))
                .andExpect(jsonPath("$[0].home_team").value("CLE"))
                .andExpect(jsonPath("$[1].away_team").value("LV"));
    }

    @Test
    void getByWeek_none_returns204() throws Exception {
        when(repo.findByWeek(2026, 18)).thenReturn(List.of());

        mockMvc.perform(get("/nfl/scoreboard/2026/18")).andExpect(status().isNoContent());
    }

    @Test
    void getByWeek_doesNotCaptureTodayOrTheBatchPost() throws Exception {
        when(repo.findToday()).thenReturn(List.of());

        mockMvc.perform(get("/nfl/scoreboard/today")).andExpect(status().isNoContent());
        verify(repo).findToday();
        verify(repo, never()).findByWeek(anyInt(), anyInt());
    }
}
