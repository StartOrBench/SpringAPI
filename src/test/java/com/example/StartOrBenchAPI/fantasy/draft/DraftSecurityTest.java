package com.example.StartOrBenchAPI.fantasy.draft;

import com.example.StartOrBenchAPI.config.SecurityConfig;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who may do what with a draft, using the production SecurityConfig, real signed tokens and the real
 * @PreAuthorize expressions. Setup is commissioner/ADMIN only; watching and picking need league membership
 * (whose turn it is gets checked in DraftService); outsiders get nothing.
 */
@WebMvcTest(DraftController.class)
@Import({SecurityConfig.class, JwtUtil.class})
@ActiveProfiles("production")
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration-ms=60000"
})
class DraftSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    // named explicitly: the @PreAuthorize SpEL looks these up as @fantasyLeagueRepository / @teamInfoRepository
    @MockitoBean(name = "fantasyLeagueRepository") private FantasyLeagueRepository fantasyLeagueRepository;
    @MockitoBean(name = "teamInfoRepository") private TeamInfoRepository teamInfoRepository;
    @MockitoBean private DraftService service;

    private static final UUID COMMISSIONER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID MEMBER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID OUTSIDER = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final String CREATE = "{\"draftType\": \"SNAKE\"}";
    private static final String PICK = "{\"playerId\": \"00000000-0000-0000-0000-0000000000f1\"}";
    private static final String ORDER = "{\"teamIds\": [\"aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa\"]}";

    private String token(UUID user, String role) {
        return "Bearer " + jwtUtil.generateToken(user.toString(), List.of(role));
    }

    private void commissionerAndMember() {
        when(fantasyLeagueRepository.isCommissioner(7L, COMMISSIONER)).thenReturn(true);
        when(teamInfoRepository.isLeagueMember(COMMISSIONER, 7L)).thenReturn(true);
        when(teamInfoRepository.isLeagueMember(MEMBER, 7L)).thenReturn(true);
    }

    // ---- setup: commissioner / admin only ----

    @Test
    void setup_commissioner_allowedOnEverySetupRoute() throws Exception {
        commissionerAndMember();
        String t = token(COMMISSIONER, "USER");

        mockMvc.perform(post("/fantasy/leagues/7/draft").contentType(MediaType.APPLICATION_JSON).content(CREATE)
                .header("Authorization", t)).andExpect(status().isCreated());
        mockMvc.perform(put("/fantasy/leagues/7/draft/order").contentType(MediaType.APPLICATION_JSON).content(ORDER)
                .header("Authorization", t)).andExpect(status().isOk());
        mockMvc.perform(post("/fantasy/leagues/7/draft/order/randomize").header("Authorization", t))
                .andExpect(status().isOk());
        mockMvc.perform(post("/fantasy/leagues/7/draft/start").header("Authorization", t)).andExpect(status().isOk());
        mockMvc.perform(delete("/fantasy/leagues/7/draft").header("Authorization", t)).andExpect(status().isNoContent());

        verify(service).startDraft(7L, COMMISSIONER);
    }

    @Test
    void setup_leagueMemberWhoIsNotCommissioner_forbiddenOnEverySetupRoute() throws Exception {
        commissionerAndMember();
        String t = token(MEMBER, "USER");

        mockMvc.perform(post("/fantasy/leagues/7/draft").contentType(MediaType.APPLICATION_JSON).content(CREATE)
                .header("Authorization", t)).andExpect(status().isForbidden());
        mockMvc.perform(put("/fantasy/leagues/7/draft/order").contentType(MediaType.APPLICATION_JSON).content(ORDER)
                .header("Authorization", t)).andExpect(status().isForbidden());
        mockMvc.perform(post("/fantasy/leagues/7/draft/order/randomize").header("Authorization", t))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/fantasy/leagues/7/draft/start").header("Authorization", t)).andExpect(status().isForbidden());
        mockMvc.perform(delete("/fantasy/leagues/7/draft").header("Authorization", t)).andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void setup_admin_allowedWithoutBeingCommissioner() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/draft").contentType(MediaType.APPLICATION_JSON).content(CREATE)
                .header("Authorization", token(OUTSIDER, "ADMIN"))).andExpect(status().isCreated());
    }

    // ---- members watch and pick ----

    @Test
    void watching_member_allowed() throws Exception {
        commissionerAndMember();
        String t = token(MEMBER, "USER");

        mockMvc.perform(get("/fantasy/leagues/7/draft").header("Authorization", t)).andExpect(status().isOk());
        mockMvc.perform(get("/fantasy/leagues/7/draft/available").header("Authorization", t)).andExpect(status().isOk());
    }

    @Test
    void watching_outsider_forbidden() throws Exception {
        commissionerAndMember();
        String t = token(OUTSIDER, "USER");

        mockMvc.perform(get("/fantasy/leagues/7/draft").header("Authorization", t)).andExpect(status().isForbidden());
        mockMvc.perform(get("/fantasy/leagues/7/draft/available").header("Authorization", t)).andExpect(status().isForbidden());
        verifyNoInteractions(service);
    }

    @Test
    void picking_member_reachesTheServiceWhichChecksTheTurn() throws Exception {
        commissionerAndMember();

        mockMvc.perform(post("/fantasy/leagues/7/draft/picks").contentType(MediaType.APPLICATION_JSON).content(PICK)
                        .header("Authorization", token(MEMBER, "USER")))
                .andExpect(status().isOk());

        verify(service).makePick(eq(7L), eq(MEMBER), eq(false), any());
    }

    @Test
    void picking_outsider_forbiddenBeforeReachingTheService() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/draft/picks").contentType(MediaType.APPLICATION_JSON).content(PICK)
                        .header("Authorization", token(OUTSIDER, "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void picking_admin_flaggedAsAdmin() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/draft/picks").contentType(MediaType.APPLICATION_JSON).content(PICK)
                        .header("Authorization", token(OUTSIDER, "ADMIN")))
                .andExpect(status().isOk());

        verify(service).makePick(eq(7L), eq(OUTSIDER), eq(true), any());
    }

    @Test
    void noToken_rejectedEverywhere() throws Exception {
        mockMvc.perform(get("/fantasy/leagues/7/draft")).andExpect(status().is4xxClientError());
        mockMvc.perform(post("/fantasy/leagues/7/draft/picks").contentType(MediaType.APPLICATION_JSON).content(PICK))
                .andExpect(status().is4xxClientError());
        mockMvc.perform(post("/fantasy/leagues/7/draft/start")).andExpect(status().is4xxClientError());

        verifyNoInteractions(service);
    }
}
