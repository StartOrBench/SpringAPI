package com.example.StartOrBenchAPI.config;

import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.springframework.beans.factory.annotation.Qualifier;
import java.util.UUID;
import java.time.OffsetDateTime;
import com.example.StartOrBenchAPI.stats.StatsFixtures;
import com.example.StartOrBenchAPI.injuries.InjuryController;
import com.example.StartOrBenchAPI.injuries.InjuryService;
import com.example.StartOrBenchAPI.nflplayers.NflPlayerController;
import com.example.StartOrBenchAPI.nflplayers.NflPlayerRepository;
import com.example.StartOrBenchAPI.nflplayers.NflPlayerService;
import com.example.StartOrBenchAPI.nflscores.dto.NflScoresDto;
import com.example.StartOrBenchAPI.mlservice.dto.MlRecentWeeklyStatsDto;
import com.example.StartOrBenchAPI.mlservice.MlServiceRepository;
import com.example.StartOrBenchAPI.mlservice.MlServiceController;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterController;
import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleController;
import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleService;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterRepository;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterService;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoController;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoService;
import com.example.StartOrBenchAPI.nfldefenses.NflDefenseController;
import com.example.StartOrBenchAPI.nfldefenses.NflDefenseRepository;
import com.example.StartOrBenchAPI.nfldefenses.NflDefenseService;
import com.example.StartOrBenchAPI.nfldefenses.NflDefenseStatsController;
import com.example.StartOrBenchAPI.nflscores.NflScoresController;
import com.example.StartOrBenchAPI.nflscores.NflScoresRepository;
import com.example.StartOrBenchAPI.nflscores.NflScoresService;
import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.stats.season.NflPlayerSeasonStatsController;
import com.example.StartOrBenchAPI.stats.season.NflPlayerSeasonStatsRepository;
import com.example.StartOrBenchAPI.stats.season.NflPlayerSeasonStatsService;
import com.example.StartOrBenchAPI.stats.season.NflTeamSeasonStatsController;
import com.example.StartOrBenchAPI.stats.season.NflTeamSeasonStatsService;
import com.example.StartOrBenchAPI.stats.weekly.NflPlayerWeeklyStatsController;
import com.example.StartOrBenchAPI.stats.weekly.NflPlayerWeeklyStatsRepository;
import com.example.StartOrBenchAPI.stats.weekly.NflPlayerWeeklyStatsService;
import com.example.StartOrBenchAPI.stats.weekly.NflTeamWeeklyStatsController;
import com.example.StartOrBenchAPI.stats.weekly.NflTeamWeeklyStatsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Runs the production SecurityConfig with the real JwtAuthenticationFilter and JwtUtil (filters on,
 * unlike the controller tests), so role rules are checked against actual signed tokens.
 */
@WebMvcTest({FantasyRosterController.class, TeamInfoController.class, NflScoresController.class, NflDefenseController.class,
        NflPlayerWeeklyStatsController.class, NflPlayerSeasonStatsController.class,
        NflTeamWeeklyStatsController.class, NflTeamSeasonStatsController.class, NflDefenseStatsController.class,
        ImportedScheduleController.class, MlServiceController.class, NflPlayerController.class, InjuryController.class})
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
    @MockitoBean private NflScoresRepository nflScoresRepository;
    @MockitoBean private NflDefenseRepository nflDefenseRepository;
    @MockitoBean private NflPlayerWeeklyStatsRepository weeklyStatsRepository;
    @MockitoBean private NflPlayerWeeklyStatsService weeklyStatsService;
    @MockitoBean private NflPlayerSeasonStatsRepository seasonStatsRepository;
    @MockitoBean private NflPlayerSeasonStatsService seasonStatsService;
    @MockitoBean private NflTeamWeeklyStatsService teamWeeklyStatsService;
    @MockitoBean private NflTeamSeasonStatsService teamSeasonStatsService;
    @MockitoBean private NflDefenseService defenseService;
    @MockitoBean private ImportedScheduleService scheduleService;
    @MockitoBean private MlServiceRepository mlServiceRepository;
    @MockitoBean private NflPlayerRepository playerRepository;
    @MockitoBean private NflPlayerService playerService;
    @MockitoBean private InjuryService injuryService;
    @Autowired @Qualifier("requestMappingHandlerMapping") private RequestMappingHandlerMapping handlerMapping;

    private static final String USER_ID = "00000000-0000-0000-0000-000000000002";

    @BeforeEach
    void stubServices() {
        when(rosterService.replaceFantasyRosters(anyList())).thenReturn(1);
        when(teamInfoService.updateLeagueStandings(anyList())).thenReturn(1);
        when(nflScoresService.upsertScoreboard(anyList())).thenReturn(1);
        when(weeklyStatsService.upsertStats(anyList())).thenReturn(1);
        when(weeklyStatsService.upsertLiveStats(anyList())).thenReturn(1);
        when(seasonStatsService.upsertStats(anyList())).thenReturn(1);
        when(teamWeeklyStatsService.upsertStats(anyList())).thenReturn(1);
        when(teamSeasonStatsService.upsertStats(anyList())).thenReturn(1);
        when(defenseService.upsertLiveStats(anyList())).thenReturn(1);
        when(playerService.upsertPlayers(anyList())).thenReturn(1);
        when(injuryService.updateInjuries(anyList())).thenReturn(1);
        when(scheduleService.replacePairings(anyList())).thenReturn(1);
        when(scheduleService.updateMatchups(anyList())).thenReturn(1);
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

    // ---- only the sign-in routes are public; every other route needs a valid token ----

    private static org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder anyMethod(String method, String path) {
        return org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request(
                org.springframework.http.HttpMethod.valueOf(method), path);
    }

    @Test
    void nflData_noToken_rejected() throws Exception {
        for (String path : List.of("/players/getAllActive", "/players/00000000-0000-0000-0000-000000000001",
                "/players?name=mahomes", "/teams/KC", "/teams/KC/roster", "/stats/2025/playerStats/1",
                "/stats/weekly/5/top_five", "/stats/weekly/2025/5/all", "/stats/weekly/2025/5/highest/QB",
                "/stats/weekly/2025/5/live-points", "/defenses", "/defenses/KC", "/defenses/KC/weekly/2025/3",
                "/defenses/fantasy/2025/5", "/nfl/scoreboard/today")) {
            mockMvc.perform(anyMethod("GET", path)).andExpect(status().isForbidden());
        }
    }

    @Test
    void nflData_validToken_reachesTheController() throws Exception {
        mockMvc.perform(anyMethod("GET", "/defenses").header("Authorization", token(USER_ID, "USER")))
                .andExpect(status().isNoContent());
        mockMvc.perform(anyMethod("GET", "/defenses/KC").header("Authorization", token(USER_ID, "USER")))
                .andExpect(status().isNotFound());
        mockMvc.perform(anyMethod("GET", "/nfl/scoreboard/today").header("Authorization", token(USER_ID, "USER")))
                .andExpect(status().isNoContent());
        mockMvc.perform(anyMethod("GET", "/stats/weekly/2025/5/live-points").header("Authorization", token(USER_ID, "USER")))
                .andExpect(status().isNoContent());
        mockMvc.perform(anyMethod("GET", "/defenses/fantasy/2025/5").header("Authorization", token(USER_ID, "USER")))
                .andExpect(status().isNoContent());
    }

    @Test
    void nflData_serviceToken_isAlsoAccepted() throws Exception {
        // the Python stats/ML service authenticates with a SERVICE token and may read stats with it
        mockMvc.perform(anyMethod("GET", "/defenses").header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isNoContent());
    }

    @Test
    void nflData_garbageToken_rejected() throws Exception {
        mockMvc.perform(anyMethod("GET", "/defenses").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isForbidden());
    }

    // ---- /ml-service/**: ML SERVICE ONLY. Only a SERVICE token gets through; the USER case is the one that
    // discriminates the rule, since anyRequest().authenticated() alone would let a USER token in. ----

    private static final String ML_RECENT = "/ml-service/stats/weekly/2025/recent?beforeWeek=6";
    private static final String ML_SCOREBOARD = "/ml-service/scoreboard/2025/6";

    private void stubMlService() {
        // the repository is a mock returning empty lists (204) unless stubbed, so stub real rows to see a 200
        when(mlServiceRepository.findRecentWeeklyStats(2025, 1, 5, null)).thenReturn(List.of(
                new MlRecentWeeklyStatsDto(StatsFixtures.weekly(UUID.fromString(USER_ID), 2025, 5), "WR", "Test Receiver")));
        when(mlServiceRepository.findScoreboardByWeek(2025, 6)).thenReturn(List.of(
                new NflScoresDto(1L, 2025, 6, OffsetDateTime.parse("2025-10-12T17:00Z"), "pre", "STATUS_SCHEDULED", 0,
                        "15:00", "KC", 0, "LV", 0)));
    }

    @Test
    void mlService_serviceToken_get200OnBothRoutes() throws Exception {
        stubMlService();
        String bearer = token("stats-service", "SERVICE");

        mockMvc.perform(anyMethod("GET", ML_RECENT).header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].position").value("WR"));
        mockMvc.perform(anyMethod("GET", ML_SCOREBOARD).header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$[0].home_team").value("KC"));
    }

    @Test
    void mlService_userAdminGarbageAndNoToken_areForbidden() throws Exception {
        stubMlService();
        List<String> bearers = new java.util.ArrayList<>(List.of(
                token(USER_ID, "USER"), token(USER_ID, "ADMIN"), "Bearer not.a.token"));
        bearers.add(null);   // no Authorization header at all

        for (String path : List.of(ML_RECENT, ML_SCOREBOARD)) {
            for (String bearer : bearers) {
                var request = anyMethod("GET", path);
                if (bearer != null) request.header("Authorization", bearer);
                mockMvc.perform(request).andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void mlService_pathVariantsAndOtherMethods_neverReachAUserToken() throws Exception {
        stubMlService();
        String user = token(USER_ID, "USER");

        for (String method : List.of("GET", "HEAD", "POST", "PUT", "DELETE")) {
            for (String path : List.of("/ml-service", "/ml-service/", ML_RECENT, "/ml-service/stats/weekly/2025/recent/?beforeWeek=6")) {
                mockMvc.perform(anyMethod(method, path).header("Authorization", user))
                        .andExpect(status().isForbidden());
            }
        }
    }

    @Test
    void mlService_everyHandlerUnderThePrefixLivesInTheMlservicePackage_andNoneMapsOutsideIt() {
        int underPrefix = 0;
        for (var entry : handlerMapping.getHandlerMethods().entrySet()) {
            boolean inPackage = entry.getValue().getBeanType().getPackageName()
                    .startsWith("com.example.StartOrBenchAPI.mlservice");
            for (String pattern : entry.getKey().getPathPatternsCondition().getPatternValues()) {
                boolean onPrefix = pattern.equals("/ml-service") || pattern.startsWith("/ml-service/");
                org.assertj.core.api.Assertions.assertThat(onPrefix)
                        .as(entry.getValue() + " maps " + pattern).isEqualTo(inPackage);
                if (onPrefix) underPrefix++;
            }
        }
        org.assertj.core.api.Assertions.assertThat(underPrefix).as("ML-service handlers found").isGreaterThanOrEqualTo(2);
    }

    @Test
    void signInRoutes_areNotBlockedBySecurity() throws Exception {
        // These controllers aren't loaded in this slice, so a permitted request falls through to 404 — what
        // matters is that it isn't stopped at the door with 401/403 for lacking a token.
        for (String path : List.of("/login", "/register", "/oauth/google", "/service-auth/token")) {
            int status = mockMvc.perform(anyMethod("POST", path)).andReturn().getResponse().getStatus();
            org.assertj.core.api.Assertions.assertThat(status).as(path).isNotIn(401, 403);
        }
    }

    @Test
    void swaggerDocs_areOpenForDev() throws Exception {
        // springdoc isn't loaded in this slice, so a permitted request falls through to 404; the point is that
        // it isn't stopped at the door with 401/403
        for (String path : List.of("/v3/api-docs", "/v3/api-docs/swagger-config", "/swagger-ui/index.html", "/swagger-ui.html")) {
            int status = mockMvc.perform(anyMethod("GET", path)).andReturn().getResponse().getStatus();
            org.assertj.core.api.Assertions.assertThat(status).as(path).isNotIn(401, 403);
        }
    }

    @Test
    void otherRoutes_noToken_rejected() throws Exception {
        for (String[] route : new String[][]{
                {"GET", "/user/00000000-0000-0000-0000-000000000001"},
                {"PUT", "/user/update/00000000-0000-0000-0000-000000000001"},
                {"GET", "/fantasy/leagues/1"},
                {"POST", "/fantasy/leagues/create"},
                {"POST", "/import"},
                {"GET", "/fantasy/rosters/1"},
                {"PUT", "/stats/projections/batch"},
                {"POST", "/nfl/scoreboard/batch"},
                {"GET", "/login"}, {"GET", "/register"}, {"GET", "/service-auth/token"}}) {
            mockMvc.perform(anyMethod(route[0], route[1])).andExpect(status().isForbidden());
        }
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

    // ---- POST /stats/{weekly,season}[/team]/final/batch ----

    private MockHttpServletRequestBuilder statsBatch(String path) {
        return post(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        [{"player_id":"00000000-0000-0000-0000-000000000003",
                          "team_id":"00000000-0000-0000-0000-000000000004",
                          "def_id":"00000000-0000-0000-0000-000000000005","season":2026,"week":6}]
                        """);
    }

    @ParameterizedTest
    @CsvSource({"/stats/weekly/final/batch", "/stats/season/final/batch",
                "/stats/weekly/team/final/batch", "/stats/season/team/final/batch", "/stats/weekly/live/batch",
                "/stats/weekly/defense/live/batch"})
    void statsBatch_serviceToken_returns200(String path) throws Exception {
        mockMvc.perform(statsBatch(path).header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));
    }

    @ParameterizedTest
    @CsvSource({"/stats/weekly/final/batch, USER", "/stats/weekly/final/batch, ADMIN",
                "/stats/season/final/batch, USER", "/stats/season/final/batch, ADMIN",
                "/stats/weekly/team/final/batch, USER", "/stats/weekly/team/final/batch, ADMIN",
                "/stats/season/team/final/batch, USER", "/stats/season/team/final/batch, ADMIN",
                "/stats/weekly/live/batch, USER", "/stats/weekly/live/batch, ADMIN",
                "/stats/weekly/defense/live/batch, USER", "/stats/weekly/defense/live/batch, ADMIN"})
    void statsBatch_userOrAdminToken_returns403(String path, String role) throws Exception {
        mockMvc.perform(statsBatch(path).header("Authorization", token(USER_ID, role)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(weeklyStatsService, seasonStatsService, teamWeeklyStatsService, teamSeasonStatsService, defenseService);
    }

    @ParameterizedTest
    @CsvSource({"/stats/weekly/final/batch", "/stats/season/final/batch",
                "/stats/weekly/team/final/batch", "/stats/season/team/final/batch", "/stats/weekly/live/batch",
                "/stats/weekly/defense/live/batch"})
    void statsBatch_noToken_returns403(String path) throws Exception {
        mockMvc.perform(statsBatch(path))
                .andExpect(status().isForbidden());
        verifyNoInteractions(weeklyStatsService, seasonStatsService, teamWeeklyStatsService, teamSeasonStatsService, defenseService);
    }

    // ---- POST /players/batch ----

    private MockHttpServletRequestBuilder playersBatch() {
        return post("/players/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content("[{\"gsis_id\":\"00-0033873\",\"team_key\":\"KC\"}]");
    }

    @Test
    void playersBatch_serviceToken_returns200() throws Exception {
        mockMvc.perform(playersBatch().header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));
    }

    @ParameterizedTest
    @CsvSource({"USER", "ADMIN"})
    void playersBatch_userOrAdminToken_returns403(String role) throws Exception {
        mockMvc.perform(playersBatch().header("Authorization", token(USER_ID, role)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(playerService);
    }

    @Test
    void playersBatch_noToken_returns403() throws Exception {
        mockMvc.perform(playersBatch())
                .andExpect(status().isForbidden());
        verifyNoInteractions(playerService);
    }

    // ---- POST /injuries/batch ----

    private MockHttpServletRequestBuilder injuriesBatch() {
        return post("/injuries/batch")
                .contentType(MediaType.APPLICATION_JSON)
                .content("[{\"injury_id\":1,\"player_id\":\"" + USER_ID + "\",\"status\":\"Out\"}]");
    }

    @Test
    void injuriesBatch_serviceToken_returns200() throws Exception {
        mockMvc.perform(injuriesBatch().header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));
    }

    @ParameterizedTest
    @CsvSource({"USER", "ADMIN"})
    void injuriesBatch_userOrAdminToken_returns403(String role) throws Exception {
        mockMvc.perform(injuriesBatch().header("Authorization", token(USER_ID, role)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(injuryService);
    }

    @Test
    void injuriesBatch_noToken_returns403() throws Exception {
        mockMvc.perform(injuriesBatch())
                .andExpect(status().isForbidden());
        verifyNoInteractions(injuryService);
    }

    // ---- POST /fantasy/schedule/batch, PUT /fantasy/schedule/matchups/batch ----

    private MockHttpServletRequestBuilder scheduleBatch(String path) {
        return path.endsWith("/matchups/batch")
                ? put(path).contentType(MediaType.APPLICATION_JSON).content("""
                        [{"matchup_id":41,"home_points":88.4}]
                        """)
                : post(path).contentType(MediaType.APPLICATION_JSON).content("""
                        [{"league_id":665,"season":2026,"week":8,"home":"00000000-0000-0000-0000-000000000001"}]
                        """);
    }

    @ParameterizedTest
    @CsvSource({"/fantasy/schedule/batch", "/fantasy/schedule/matchups/batch"})
    void scheduleBatch_serviceToken_returns200(String path) throws Exception {
        mockMvc.perform(scheduleBatch(path).header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));
    }

    @ParameterizedTest
    @CsvSource({"/fantasy/schedule/batch, USER", "/fantasy/schedule/batch, ADMIN",
                "/fantasy/schedule/matchups/batch, USER", "/fantasy/schedule/matchups/batch, ADMIN"})
    void scheduleBatch_userOrAdminToken_returns403(String path, String role) throws Exception {
        mockMvc.perform(scheduleBatch(path).header("Authorization", token(USER_ID, role)))
                .andExpect(status().isForbidden());
        verifyNoInteractions(scheduleService);
    }

    @ParameterizedTest
    @CsvSource({"/fantasy/schedule/batch", "/fantasy/schedule/matchups/batch"})
    void scheduleBatch_noToken_returns403(String path) throws Exception {
        mockMvc.perform(scheduleBatch(path))
                .andExpect(status().isForbidden());
        verifyNoInteractions(scheduleService);
    }
}
