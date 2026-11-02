package com.example.StartOrBenchAPI.fantasy.leagues;

import com.example.StartOrBenchAPI.config.SecurityConfig;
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
 * Only the league's commissioner (or an ADMIN) may update it; delete also allows any member of an
 * imported league (canDeleteLeague). Runs the production
 * SecurityConfig with real signed tokens and the real @PreAuthorize expression; the repository's
 * repository's access answers are the only thing mocked.
 */
@WebMvcTest(FantasyLeagueController.class)
@Import({SecurityConfig.class, JwtUtil.class})
@ActiveProfiles("production")
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration-ms=60000"
})
class FantasyLeagueOwnershipSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    // named explicitly: the @PreAuthorize SpEL looks the repository up as @fantasyLeagueRepository
    @MockitoBean(name = "fantasyLeagueRepository") private FantasyLeagueRepository fantasyLeagueRepository;
    @MockitoBean private LeagueService service;

    private static final UUID COMMISSIONER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID OTHER_USER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final String BODY = "{\"leagueName\": \"Renamed\"}";

    private String token(UUID user, String role) {
        return "Bearer " + jwtUtil.generateToken(user.toString(), List.of(role));
    }

    // ---- PUT /fantasy/leagues/update/{leagueId} ----

    @Test
    void update_commissioner_allowed() throws Exception {
        when(fantasyLeagueRepository.isCommissioner(7L, COMMISSIONER)).thenReturn(true);

        mockMvc.perform(put("/fantasy/leagues/update/7").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .header("Authorization", token(COMMISSIONER, "USER")))
                .andExpect(status().isOk());

        verify(service).updateLeague(eq(7L), any());
    }

    @Test
    void update_otherUser_forbidden() throws Exception {
        when(fantasyLeagueRepository.isCommissioner(7L, OTHER_USER)).thenReturn(false);

        mockMvc.perform(put("/fantasy/leagues/update/7").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .header("Authorization", token(OTHER_USER, "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void update_admin_allowedEvenIfNotCommissioner() throws Exception {
        when(fantasyLeagueRepository.isCommissioner(7L, OTHER_USER)).thenReturn(false);

        mockMvc.perform(put("/fantasy/leagues/update/7").contentType(MediaType.APPLICATION_JSON).content(BODY)
                        .header("Authorization", token(OTHER_USER, "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void update_noToken_rejected() throws Exception {
        mockMvc.perform(put("/fantasy/leagues/update/7").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().is4xxClientError());

        verifyNoInteractions(service);
    }

    // ---- DELETE /fantasy/leagues/{leagueId} ----

    @Test
    void delete_commissionerOrImportedLeagueMember_allowed() throws Exception {
        when(fantasyLeagueRepository.canDeleteLeague(7L, COMMISSIONER)).thenReturn(true);

        mockMvc.perform(delete("/fantasy/leagues/7").header("Authorization", token(COMMISSIONER, "USER")))
                .andExpect(status().isNoContent());

        verify(service).deleteLeague(7L);
    }

    @Test
    void delete_userWithNoAccess_forbidden() throws Exception {
        when(fantasyLeagueRepository.canDeleteLeague(7L, OTHER_USER)).thenReturn(false);

        mockMvc.perform(delete("/fantasy/leagues/7").header("Authorization", token(OTHER_USER, "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void delete_admin_allowedEvenIfNotCommissioner() throws Exception {
        when(fantasyLeagueRepository.canDeleteLeague(7L, OTHER_USER)).thenReturn(false);

        mockMvc.perform(delete("/fantasy/leagues/7").header("Authorization", token(OTHER_USER, "ADMIN")))
                .andExpect(status().isNoContent());
    }

    @Test
    void delete_noToken_rejected() throws Exception {
        mockMvc.perform(delete("/fantasy/leagues/7")).andExpect(status().is4xxClientError());

        verifyNoInteractions(service);
    }

    // ---- /fantasy/leagues/{leagueId}/join-code ----

    @Test
    void joinCode_commissioner_allowed() throws Exception {
        when(fantasyLeagueRepository.isCommissioner(7L, COMMISSIONER)).thenReturn(true);

        mockMvc.perform(post("/fantasy/leagues/7/join-code").header("Authorization", token(COMMISSIONER, "USER")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/fantasy/leagues/7/join-code").header("Authorization", token(COMMISSIONER, "USER")))
                .andExpect(status().isOk());
        mockMvc.perform(delete("/fantasy/leagues/7/join-code").header("Authorization", token(COMMISSIONER, "USER")))
                .andExpect(status().isNoContent());
    }

    @Test
    void joinCode_otherUser_forbidden() throws Exception {
        when(fantasyLeagueRepository.isCommissioner(7L, OTHER_USER)).thenReturn(false);

        mockMvc.perform(post("/fantasy/leagues/7/join-code").header("Authorization", token(OTHER_USER, "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(service);
    }

    @Test
    void joinCode_admin_allowedEvenIfNotCommissioner() throws Exception {
        when(fantasyLeagueRepository.isCommissioner(7L, OTHER_USER)).thenReturn(false);

        mockMvc.perform(post("/fantasy/leagues/7/join-code").header("Authorization", token(OTHER_USER, "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void joinCode_noToken_rejected() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/join-code")).andExpect(status().is4xxClientError());

        verifyNoInteractions(service);
    }

    // ---- POST /fantasy/leagues/join ----

    @Test
    void joinByCode_anySignedInUserReachesTheService() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/join").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"ABCD2345\", \"teamName\": \"My Team\"}")
                        .header("Authorization", token(OTHER_USER, "USER")))
                .andExpect(status().isOk());

        verify(service).joinByCode(OTHER_USER, "ABCD2345", "My Team");
    }

    @Test
    void joinByCode_noToken_rejected() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/join").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"code\": \"ABCD2345\", \"teamName\": \"My Team\"}"))
                .andExpect(status().is4xxClientError());

        verifyNoInteractions(service);
    }
}
