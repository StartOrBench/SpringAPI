package com.example.StartOrBenchAPI.fantasy.invites;

import com.example.StartOrBenchAPI.config.SecurityConfig;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventController;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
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
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who may do what with invites and history, using the production SecurityConfig, real signed tokens and
 * the real @PreAuthorize expressions. Only the repositories' access answers are mocked.
 */
@WebMvcTest({LeagueInviteController.class, LeagueEventController.class})
@Import({SecurityConfig.class, JwtUtil.class})
@ActiveProfiles("production")
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration-ms=60000"
})
class LeagueInviteSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    // named explicitly: the @PreAuthorize SpEL looks these up as @fantasyLeagueRepository / @teamInfoRepository
    @MockitoBean(name = "fantasyLeagueRepository") private FantasyLeagueRepository fantasyLeagueRepository;
    @MockitoBean(name = "teamInfoRepository") private TeamInfoRepository teamInfoRepository;
    @MockitoBean private LeagueInviteService service;
    @MockitoBean private LeagueInviteRepository inviteRepo;
    @MockitoBean private LeagueEventRepository eventRepo;

    private static final UUID COMMISSIONER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID MEMBER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID OUTSIDER = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID INVITE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final String BODY = "{\"email\": \"bob@x.com\"}";

    private String token(UUID user, String role) {
        return "Bearer " + jwtUtil.generateToken(user.toString(), List.of(role));
    }

    // ---- commissioner-only: send / list / revoke ----

    @Test
    void sendInvite_commissioner_allowed() throws Exception {
        when(fantasyLeagueRepository.isCommissioner(7L, COMMISSIONER)).thenReturn(true);

        mockMvc.perform(post("/fantasy/leagues/7/invites").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .header("Authorization", token(COMMISSIONER, "USER")))
                .andExpect(status().isCreated());

        verify(service).invite(7L, COMMISSIONER, "bob@x.com");
    }

    @Test
    void sendInvite_leagueMemberWhoIsNotCommissioner_forbidden() throws Exception {
        when(fantasyLeagueRepository.isCommissioner(7L, MEMBER)).thenReturn(false);

        mockMvc.perform(post("/fantasy/leagues/7/invites").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .header("Authorization", token(MEMBER, "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void sendInvite_admin_allowed() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/invites").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .header("Authorization", token(OUTSIDER, "ADMIN")))
                .andExpect(status().isCreated());
    }

    @Test
    void sendInvite_noToken_rejected() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/invites").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().is4xxClientError());

        verifyNoInteractions(service);
    }

    @Test
    void listInvites_nonCommissioner_forbidden() throws Exception {
        mockMvc.perform(get("/fantasy/leagues/7/invites").header("Authorization", token(MEMBER, "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(inviteRepo);
    }

    @Test
    void revokeInvite_commissioner_allowed() throws Exception {
        when(fantasyLeagueRepository.isCommissioner(7L, COMMISSIONER)).thenReturn(true);

        mockMvc.perform(delete("/fantasy/leagues/7/invites/" + INVITE)
                        .header("Authorization", token(COMMISSIONER, "USER")))
                .andExpect(status().isNoContent());
    }

    @Test
    void revokeInvite_nonCommissioner_forbidden() throws Exception {
        mockMvc.perform(delete("/fantasy/leagues/7/invites/" + INVITE)
                        .header("Authorization", token(MEMBER, "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    // ---- invitee actions: any signed-in user; ownership of the invite is enforced in the service ----

    @Test
    void inviteeActions_anySignedInUserReachesTheService() throws Exception {
        mockMvc.perform(get("/fantasy/invites").header("Authorization", token(OUTSIDER, "USER")))
                .andExpect(status().isOk());
        mockMvc.perform(post("/fantasy/invites/" + INVITE + "/decline")
                        .header("Authorization", token(OUTSIDER, "USER")))
                .andExpect(status().isNoContent());

        verify(service).decline(INVITE, OUTSIDER);
    }

    @Test
    void inviteeActions_noToken_rejected() throws Exception {
        mockMvc.perform(get("/fantasy/invites")).andExpect(status().is4xxClientError());
        mockMvc.perform(post("/fantasy/invites/" + INVITE + "/decline")).andExpect(status().is4xxClientError());

        verifyNoInteractions(service, inviteRepo);
    }

    // ---- GET /fantasy/leagues/{id}/history: members only ----

    @Test
    void history_member_allowedWithoutRestrictedEvents() throws Exception {
        when(teamInfoRepository.isLeagueMember(MEMBER, 7L)).thenReturn(true);
        when(fantasyLeagueRepository.isCommissioner(7L, MEMBER)).thenReturn(false);

        mockMvc.perform(get("/fantasy/leagues/7/history").header("Authorization", token(MEMBER, "USER")))
                .andExpect(status().isOk());

        verify(eventRepo).findByLeague(7L, false, 0, 25);
    }

    @Test
    void history_commissioner_seesRestrictedEvents() throws Exception {
        when(teamInfoRepository.isLeagueMember(COMMISSIONER, 7L)).thenReturn(true);
        when(fantasyLeagueRepository.isCommissioner(7L, COMMISSIONER)).thenReturn(true);

        mockMvc.perform(get("/fantasy/leagues/7/history").header("Authorization", token(COMMISSIONER, "USER")))
                .andExpect(status().isOk());

        verify(eventRepo).findByLeague(7L, true, 0, 25);
    }

    @Test
    void history_nonMember_forbidden() throws Exception {
        when(teamInfoRepository.isLeagueMember(OUTSIDER, 7L)).thenReturn(false);

        mockMvc.perform(get("/fantasy/leagues/7/history").header("Authorization", token(OUTSIDER, "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(eventRepo);
    }

    @Test
    void history_admin_allowedAndSeesRestrictedEvents() throws Exception {
        mockMvc.perform(get("/fantasy/leagues/7/history").header("Authorization", token(OUTSIDER, "ADMIN")))
                .andExpect(status().isOk());

        verify(eventRepo).findByLeague(any(), org.mockito.ArgumentMatchers.eq(true), org.mockito.ArgumentMatchers.eq(0), org.mockito.ArgumentMatchers.eq(25));
    }

    @Test
    void history_noToken_rejected() throws Exception {
        mockMvc.perform(get("/fantasy/leagues/7/history")).andExpect(status().is4xxClientError());

        verifyNoInteractions(eventRepo);
    }
}
