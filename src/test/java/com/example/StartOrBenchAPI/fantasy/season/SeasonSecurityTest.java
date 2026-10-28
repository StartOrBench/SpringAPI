package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.config.SecurityConfig;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.season.dto.MatchupsDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who may read a league's matchups and standings and who may retry the season start, using the production
 * SecurityConfig, real signed tokens and the real @PreAuthorize expressions.
 */
@WebMvcTest(SeasonController.class)
@Import({SecurityConfig.class, JwtUtil.class})
@ActiveProfiles("production")
@TestPropertySource(properties = {
        "jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "jwt.expiration-ms=60000"
})
class SeasonSecurityTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtUtil jwtUtil;

    @MockitoBean(name = "fantasyLeagueRepository") private FantasyLeagueRepository fantasyLeagueRepository;
    @MockitoBean(name = "teamInfoRepository") private TeamInfoRepository teamInfoRepository;
    @MockitoBean private SeasonService seasonService;
    @MockitoBean private ScheduleService scheduleService;

    private static final UUID COMMISSIONER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID MEMBER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID OUTSIDER = UUID.fromString("00000000-0000-0000-0000-000000000003");

    private String token(String subject, String role) {
        return "Bearer " + jwtUtil.generateToken(subject, List.of(role));
    }

    private void members() {
        when(fantasyLeagueRepository.isCommissioner(7L, COMMISSIONER)).thenReturn(true);
        when(teamInfoRepository.isLeagueMember(COMMISSIONER, 7L)).thenReturn(true);
        when(teamInfoRepository.isLeagueMember(MEMBER, 7L)).thenReturn(true);
        when(seasonService.matchups(7L, null)).thenReturn(new MatchupsDto(7L, null, List.of()));
    }

    @Test
    void reads_member_get200() throws Exception {
        members();

        mockMvc.perform(get("/fantasy/leagues/7/matchups").header("Authorization", token(MEMBER.toString(), "USER")))
                .andExpect(status().isOk());
        mockMvc.perform(get("/fantasy/leagues/7/standings").header("Authorization", token(MEMBER.toString(), "USER")))
                .andExpect(status().isOk());
    }

    @Test
    void reads_nonMember_get403AndNothingIsRead() throws Exception {
        members();

        mockMvc.perform(get("/fantasy/leagues/7/matchups").header("Authorization", token(OUTSIDER.toString(), "USER")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/fantasy/leagues/7/standings").header("Authorization", token(OUTSIDER.toString(), "USER")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(seasonService);
    }

    @Test
    void reads_aLeagueThatDoesNotExist_isForbiddenLikeANonMemberNotNotFound() throws Exception {
        // nobody is a member of league 999, so a member can't probe which league ids exist
        mockMvc.perform(get("/fantasy/leagues/999/matchups").header("Authorization", token(MEMBER.toString(), "USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void reads_admin_getsInWithoutMembership() throws Exception {
        mockMvc.perform(get("/fantasy/leagues/7/standings").header("Authorization", token(OUTSIDER.toString(), "ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void reads_serviceToken_get403NotAServerError() throws Exception {
        // the SERVICE principal is "stats-service", not a UUID: the role check must run before it is parsed
        mockMvc.perform(get("/fantasy/leagues/7/matchups").header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/fantasy/leagues/7/standings").header("Authorization", token("stats-service", "SERVICE")))
                .andExpect(status().isForbidden());

        verifyNoInteractions(seasonService);
    }

    @Test
    void reads_noToken_isRejected() throws Exception {
        mockMvc.perform(get("/fantasy/leagues/7/standings")).andExpect(status().isForbidden());
    }

    @Test
    void retry_commissioner_runsGeneration() throws Exception {
        members();

        mockMvc.perform(post("/fantasy/leagues/7/season/generate")
                .header("Authorization", token(COMMISSIONER.toString(), "USER"))).andExpect(status().isOk());

        verify(scheduleService).generate(7L, COMMISSIONER);
    }

    @Test
    void retry_ordinaryMember_get403() throws Exception {
        members();

        mockMvc.perform(post("/fantasy/leagues/7/season/generate")
                .header("Authorization", token(MEMBER.toString(), "USER"))).andExpect(status().isForbidden());

        verifyNoInteractions(scheduleService);
    }

    @Test
    void retry_admin_allowed_serviceToken_forbidden() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/season/generate")
                .header("Authorization", token(OUTSIDER.toString(), "ADMIN"))).andExpect(status().isOk());
        mockMvc.perform(post("/fantasy/leagues/7/season/generate")
                .header("Authorization", token("stats-service", "SERVICE"))).andExpect(status().isForbidden());
    }
}
