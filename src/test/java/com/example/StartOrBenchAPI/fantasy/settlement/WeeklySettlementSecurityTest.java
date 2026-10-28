package com.example.StartOrBenchAPI.fantasy.settlement;

import com.example.StartOrBenchAPI.config.SecurityConfig;
import com.example.StartOrBenchAPI.fantasy.settlement.dto.SettleResponse;
import com.example.StartOrBenchAPI.security.JwtUtil;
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

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * POST /fantasy/leagues/weekly/settle with the production SecurityConfig and real signed tokens: SERVICE only
 * (a user, even an ADMIN, scores nothing), and the body is validated strictly.
 */
@WebMvcTest(WeeklySettlementController.class)
@Import({SecurityConfig.class, JwtUtil.class})
@ActiveProfiles("production")
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration-ms=60000"
})
class WeeklySettlementSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;
    @MockitoBean private WeeklySettlementService service;

    private static final String USER_ID = "00000000-0000-0000-0000-000000000001";

    private String token(String subject, String role) {
        return "Bearer " + jwtUtil.generateToken(subject, List.of(role));
    }

    private MockHttpServletRequestBuilder settle(String body) {
        return post("/fantasy/leagues/weekly/settle").contentType(MediaType.APPLICATION_JSON).content(body);
    }

    @Test
    void serviceToken_runsTheSettlementAndGetsBothLists() throws Exception {
        when(service.settleWeek(2026, 5)).thenReturn(new SettleResponse(
                List.of(new SettleResponse.Settled(7L, 5, 6, "IN_SEASON")),
                List.of(new SettleResponse.Skipped(8L, "GAMES_NOT_FINAL"))));

        mockMvc.perform(settle("{\"season\":2026,\"week\":5}").header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settled[0].leagueId").value(7))
                .andExpect(jsonPath("$.settled[0].newCurrentWeek").value(6))
                .andExpect(jsonPath("$.settled[0].leagueStatus").value("IN_SEASON"))
                .andExpect(jsonPath("$.skipped[0].reason").value("GAMES_NOT_FINAL"));
    }

    @Test
    void noLeagueWaiting_isOkWithEmptyLists() throws Exception {
        when(service.settleWeek(2026, 5)).thenReturn(new SettleResponse(List.of(), List.of()));

        mockMvc.perform(settle("{\"season\":2026,\"week\":5}").header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.settled").isEmpty())
                .andExpect(jsonPath("$.skipped").isEmpty());
    }

    @Test
    void userAndAdminTokens_get403AndNothingRuns() throws Exception {
        mockMvc.perform(settle("{\"season\":2026,\"week\":5}").header("Authorization", token(USER_ID, "USER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(settle("{\"season\":2026,\"week\":5}").header("Authorization", token(USER_ID, "ADMIN")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void noTokenOrGarbageToken_isRejected() throws Exception {
        // this API answers 403 (not 401) to a missing/invalid token on every route; see SecurityConfigTest
        mockMvc.perform(settle("{\"season\":2026,\"week\":5}")).andExpect(status().isForbidden());
        mockMvc.perform(settle("{\"season\":2026,\"week\":5}").header("Authorization", "Bearer not.a.token"))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void invalidBodies_get400() throws Exception {
        String t = token("stats-service", "SERVICE");
        for (String body : new String[]{"{\"season\":2026,\"week\":0}", "{\"season\":2026,\"week\":19}",
                "{\"season\":2026}", "{\"week\":5}", "{\"season\":2026,\"week\":5,\"extra\":true}",
                "{\"season\":\"x\",\"week\":5}", "not json", ""}) {
            mockMvc.perform(settle(body).header("Authorization", t)).andExpect(status().isBadRequest());
        }
        verifyNoInteractions(service);
    }

    @Test
    void theRouteIsPostOnly() throws Exception {
        mockMvc.perform(get("/fantasy/leagues/weekly/settle").header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().is4xxClientError());
        verify(service, org.mockito.Mockito.never()).settleWeek(org.mockito.ArgumentMatchers.anyInt(), org.mockito.ArgumentMatchers.anyInt());
    }
}
