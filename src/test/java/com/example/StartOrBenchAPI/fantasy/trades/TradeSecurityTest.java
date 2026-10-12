package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.config.SecurityConfig;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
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

import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * The URL-level rules for trades, with the production SecurityConfig, real signed tokens and the real
 * @PreAuthorize expressions: you need to be in the league to propose or list its trades. Which party may accept,
 * decline, cancel or undo a given trade depends on the trade, so TradeService decides that (see TradeServiceTest);
 * here those routes just need a valid token.
 */
@WebMvcTest(TradeController.class)
@Import({SecurityConfig.class, JwtUtil.class})
@ActiveProfiles("production")
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration-ms=60000"
})
class TradeSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    // named explicitly: the @PreAuthorize SpEL looks it up as @teamInfoRepository
    @MockitoBean(name = "teamInfoRepository") private TeamInfoRepository teamInfoRepository;
    @MockitoBean private TradeService service;

    private static final UUID MEMBER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OUTSIDER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID TRADE = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    private static final String PROPOSAL = "{\"recipientTeamId\": \"bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb\","
            + " \"give\": {\"playerIds\": [\"00000000-0000-0000-0000-0000000000a1\"]}}";

    private String token(UUID user, String role) {
        return "Bearer " + jwtUtil.generateToken(user.toString(), List.of(role));
    }

    @Test
    void propose_leagueMember_allowed() throws Exception {
        when(teamInfoRepository.isLeagueMember(MEMBER, 7L)).thenReturn(true);

        mockMvc.perform(post("/fantasy/leagues/7/trades").contentType(MediaType.APPLICATION_JSON).content(PROPOSAL)
                        .header("Authorization", token(MEMBER, "USER")))
                .andExpect(status().isCreated());

        verify(service).propose(eq(7L), eq(MEMBER), any());
    }

    @Test
    void propose_outsider_forbidden() throws Exception {
        when(teamInfoRepository.isLeagueMember(OUTSIDER, 7L)).thenReturn(false);

        mockMvc.perform(post("/fantasy/leagues/7/trades").contentType(MediaType.APPLICATION_JSON).content(PROPOSAL)
                        .header("Authorization", token(OUTSIDER, "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void propose_adminWithoutATeam_forbiddenByUrlRuleToo() throws Exception {
        // admins can read trades but have no team to propose from
        mockMvc.perform(post("/fantasy/leagues/7/trades").contentType(MediaType.APPLICATION_JSON).content(PROPOSAL)
                        .header("Authorization", token(OUTSIDER, "ADMIN")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void list_memberAllowed_outsiderForbidden_adminAllowed() throws Exception {
        when(teamInfoRepository.isLeagueMember(MEMBER, 7L)).thenReturn(true);
        when(teamInfoRepository.isLeagueMember(OUTSIDER, 7L)).thenReturn(false);

        mockMvc.perform(get("/fantasy/leagues/7/trades").header("Authorization", token(MEMBER, "USER")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/fantasy/leagues/7/trades").header("Authorization", token(OUTSIDER, "USER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/fantasy/leagues/7/trades").header("Authorization", token(OUTSIDER, "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void tradeActions_anySignedInUserReachesTheServiceWhichDecidesWhoMay() throws Exception {
        String t = token(OUTSIDER, "USER");

        mockMvc.perform(get("/fantasy/trades/" + TRADE).header("Authorization", t)).andExpect(status().isOk());
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/accept").header("Authorization", t)).andExpect(status().isOk());
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/decline").header("Authorization", t)).andExpect(status().isOk());
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/cancel").header("Authorization", t)).andExpect(status().isOk());
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/reverse").header("Authorization", t)).andExpect(status().isOk());

        verify(service).accept(TRADE, OUTSIDER, false);
        verify(service).reverse(TRADE, OUTSIDER, false);
    }

    @Test
    void everything_noToken_rejected() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/trades").contentType(MediaType.APPLICATION_JSON).content(PROPOSAL))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(get("/fantasy/leagues/7/trades")).andExpect(status().is4xxClientError());
        mockMvc.perform(get("/fantasy/trades/" + TRADE)).andExpect(status().is4xxClientError());
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/accept")).andExpect(status().is4xxClientError());
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/reverse")).andExpect(status().is4xxClientError());

        verifyNoInteractions(service);
    }
}
