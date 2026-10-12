package com.example.StartOrBenchAPI.config;

import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterController;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterRepository;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterService;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoController;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoService;
import com.example.StartOrBenchAPI.nfldefenses.NflDefenseController;
import com.example.StartOrBenchAPI.nfldefenses.NflDefenseRepository;
import com.example.StartOrBenchAPI.nflscores.NflScoresController;
import com.example.StartOrBenchAPI.nflscores.NflScoresService;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.util.List;

import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the production SecurityConfig with the real JwtAuthenticationFilter and JwtUtil (filters on,
 * unlike the controller tests), so role rules are checked against actual signed tokens.
 */
@WebMvcTest({FantasyRosterController.class, TeamInfoController.class, NflScoresController.class, NflDefenseController.class})
@Import({SecurityConfig.class, JwtUtil.class})
@ActiveProfiles("production")
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration-ms=60000"
})
class SecurityConfigTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    @MockitoBean private FantasyRosterRepository rosterRepo;
    @MockitoBean private FantasyRosterService rosterService;
    @MockitoBean private TeamInfoRepository teamInfoRepository;
    @MockitoBean private TeamInfoService teamInfoService;
    @MockitoBean private NflScoresService nflScoresService;
    @MockitoBean private NflDefenseRepository nflDefenseRepository;

    private static final String USER_ID = "00000000-0000-0000-0000-000000000002";

    @BeforeEach
    void stubServices() {
        when(rosterService.replaceFantasyRosters(anyList())).thenReturn(1);
        when(teamInfoService.updateLeagueStandings(anyList())).thenReturn(1);
        when(nflScoresService.upsertScoreboard(anyList())).thenReturn(1);
    }

    private String token(String subject, String role) {
        return "Bearer " + jwtUtil.generateToken(subject, List.of(role));
    }

    private MockHttpServletRequestBuilder rostersBatch() {
        return post("/fantasy/rosters/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        [{"roster_id":"00000000-0000-0000-0000-000000000001",
                          "player_id":"00000000-0000-0000-0000-000000000003","is_starter":true}]
                        """);
    }

    private MockHttpServletRequestBuilder standingsBatch() {
        return post("/fantasy/teams/standings/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        [{"league_id":42,"provider_team_id":1,"team_name":"Team 1","owner_name":"owner1",
                          "wins":3,"losses":1,"tot_points":250.5}]
                        """);
    }

    private MockHttpServletRequestBuilder scoreboardBatch() {
        return post("/nfl/scoreboard/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        [{"gameid":401872964,"season":2026,"week":4,"game_datetime":"2026-10-02T00:15Z",
                          "game_state":"in","game_status":"STATUS_IN_PROGRESS","period":4,"gameclock":"14:11",
                          "home_team":"CLE","home_score":21,"away_team":"PIT","away_score":16}]
                        """);
    }

    // ---- GET /defenses/** is public reference data, like /players, /teams and /stats ----

    @Test
    void defenses_noToken_isPublic() throws Exception {
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/defenses"))
                .andExpect(status().isNoContent());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/defenses/KC"))
                .andExpect(status().isNotFound());
        mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get("/defenses/KC/weekly/2025/3"))
                .andExpect(status().isNotFound());
    }

    // ---- POST /fantasy/rosters/batch ----

    @Test
    void rostersBatch_serviceToken_returns200() throws Exception {
        mockMvc.perform(rostersBatch().header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));
    }

    @Test
    void rostersBatch_userToken_returns403() throws Exception {
        mockMvc.perform(rostersBatch().header("Authorization", token(USER_ID, "USER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(rosterService);
    }

    @Test
    void rostersBatch_adminToken_returns403() throws Exception {
        mockMvc.perform(rostersBatch().header("Authorization", token(USER_ID, "ADMIN")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(rosterService);
    }

    @Test
    void rostersBatch_noToken_returns403() throws Exception {
        mockMvc.perform(rostersBatch())
                .andExpect(status().isForbidden());
        verifyNoInteractions(rosterService);
    }

    // ---- POST /fantasy/teams/standings/batch ----

    @Test
    void standingsBatch_serviceToken_returns200() throws Exception {
        mockMvc.perform(standingsBatch().header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));
    }

    @Test
    void standingsBatch_userToken_returns403() throws Exception {
        mockMvc.perform(standingsBatch().header("Authorization", token(USER_ID, "USER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(teamInfoService);
    }

    @Test
    void standingsBatch_adminToken_returns403() throws Exception {
        mockMvc.perform(standingsBatch().header("Authorization", token(USER_ID, "ADMIN")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(teamInfoService);
    }

    @Test
    void standingsBatch_noToken_returns403() throws Exception {
        mockMvc.perform(standingsBatch())
                .andExpect(status().isForbidden());
        verifyNoInteractions(teamInfoService);
    }

    // ---- POST /nfl/scoreboard/batch ----

    @Test
    void scoreboardBatch_serviceToken_returns200() throws Exception {
        mockMvc.perform(scoreboardBatch().header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));
    }

    @Test
    void scoreboardBatch_userToken_returns403() throws Exception {
        mockMvc.perform(scoreboardBatch().header("Authorization", token(USER_ID, "USER")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(nflScoresService);
    }

    @Test
    void scoreboardBatch_adminToken_returns403() throws Exception {
        mockMvc.perform(scoreboardBatch().header("Authorization", token(USER_ID, "ADMIN")))
                .andExpect(status().isForbidden());
        verifyNoInteractions(nflScoresService);
    }

    @Test
    void scoreboardBatch_noToken_returns403() throws Exception {
        mockMvc.perform(scoreboardBatch())
                .andExpect(status().isForbidden());
        verifyNoInteractions(nflScoresService);
    }
}
