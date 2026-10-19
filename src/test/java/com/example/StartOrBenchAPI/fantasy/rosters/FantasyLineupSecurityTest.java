package com.example.StartOrBenchAPI.fantasy.rosters;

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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Only a team's own owner (or an ADMIN) may set its lineup — not the commissioner, not other league members.
 * Uses the production SecurityConfig, real signed tokens and the real @PreAuthorize expression.
 */
@WebMvcTest(FantasyLineupController.class)
@Import({SecurityConfig.class, JwtUtil.class})
@ActiveProfiles("production")
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration-ms=60000"
})
class FantasyLineupSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    // named explicitly: the @PreAuthorize SpEL looks it up as @teamInfoRepository
    @MockitoBean(name = "teamInfoRepository") private TeamInfoRepository teamInfoRepository;
    @MockitoBean private FantasyLineupService service;

    private static final UUID TEAM = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID OWNER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID COMMISSIONER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID LEAGUE_MATE = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final String BODY = "{\"playerIds\": [\"00000000-0000-0000-0000-0000000000a1\"]}";

    private String token(UUID user, String role) {
        return "Bearer " + jwtUtil.generateToken(user.toString(), List.of(role));
    }

    private org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder lineup() {
        return put("/fantasy/rosters/" + TEAM + "/lineup").contentType(MediaType.APPLICATION_JSON).content(BODY);
    }

    @Test
    void owner_allowed() throws Exception {
        when(teamInfoRepository.isTeamOwner(OWNER, TEAM)).thenReturn(true);

        mockMvc.perform(lineup().header("Authorization", token(OWNER, "USER"))).andExpect(status().isOk());

        verify(service).setLineup(eq(TEAM), any());
    }

    @Test
    void commissionerOfTheLeagueButNotTheTeamOwner_forbidden() throws Exception {
        when(teamInfoRepository.isTeamOwner(COMMISSIONER, TEAM)).thenReturn(false);

        mockMvc.perform(lineup().header("Authorization", token(COMMISSIONER, "USER"))).andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void leagueMateWhoDoesNotOwnTheTeam_forbidden() throws Exception {
        when(teamInfoRepository.isTeamOwner(LEAGUE_MATE, TEAM)).thenReturn(false);
        when(teamInfoRepository.isLeagueMate(LEAGUE_MATE, TEAM)).thenReturn(true);

        mockMvc.perform(lineup().header("Authorization", token(LEAGUE_MATE, "USER"))).andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void admin_allowed() throws Exception {
        mockMvc.perform(lineup().header("Authorization", token(LEAGUE_MATE, "ADMIN"))).andExpect(status().isOk());

        verify(service).setLineup(eq(TEAM), any());
    }

    @Test
    void noToken_rejected() throws Exception {
        mockMvc.perform(lineup()).andExpect(status().is4xxClientError());

        verifyNoInteractions(service);
    }
}
