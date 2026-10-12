package com.example.StartOrBenchAPI.fantasy.events;

import com.example.StartOrBenchAPI.fantasy.events.dto.LeagueEventDto;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.security.JwtUtil;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.Authentication;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LeagueEventController.class)
@AutoConfigureMockMvc(addFilters = false)
class LeagueEventControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private LeagueEventRepository repo;
    @MockitoBean private FantasyLeagueRepository leagueRepo;
    @MockitoBean private JwtUtil jwtUtil;

    private static final UUID USER = UUID.fromString("00000000-0000-0000-0000-000000000001");

    // the controller takes the caller as an Authentication, which MockMvc resolves from the request principal
    private Authentication auth(String... roles) {
        return new UsernamePasswordAuthenticationToken(
                USER.toString(), null, Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList());
    }

    private LeagueEventDto event() throws Exception {
        return new LeagueEventDto(5L, 7L, "MEMBER_JOINED", USER, USER,
                new ObjectMapper().readTree("{\"username\":\"bob\"}"), OffsetDateTime.now());
    }

    @Test
    void history_member_returnsPublicEventsOnly() throws Exception {
        when(leagueRepo.isCommissioner(7L, USER)).thenReturn(false);
        when(repo.findByLeague(7L, false, 0, 25)).thenReturn(List.of(event()));

        mockMvc.perform(get("/fantasy/leagues/7/history").principal(auth("ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventType").value("MEMBER_JOINED"))
                .andExpect(jsonPath("$[0].payload.username").value("bob"));
    }

    @Test
    void history_commissioner_includesCommissionerOnlyEvents() throws Exception {
        when(leagueRepo.isCommissioner(7L, USER)).thenReturn(true);
        when(repo.findByLeague(7L, true, 1, 10)).thenReturn(List.of(event()));

        mockMvc.perform(get("/fantasy/leagues/7/history?page=1&size=10").principal(auth("ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].eventId").value(5));
    }

    @Test
    void history_admin_includesCommissionerOnlyEventsWithoutBeingCommissioner() throws Exception {
        when(leagueRepo.isCommissioner(7L, USER)).thenReturn(false);
        when(repo.findByLeague(7L, true, 0, 25)).thenReturn(List.of(event()));

        mockMvc.perform(get("/fantasy/leagues/7/history").principal(auth("ROLE_ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void history_noEvents_returns200WithEmptyList() throws Exception {
        when(leagueRepo.isCommissioner(7L, USER)).thenReturn(false);
        when(repo.findByLeague(7L, false, 0, 25)).thenReturn(List.of());

        mockMvc.perform(get("/fantasy/leagues/7/history").principal(auth("ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    @Test
    void history_badPaging_returns400() throws Exception {
        when(leagueRepo.isCommissioner(7L, USER)).thenReturn(false);
        when(repo.findByLeague(7L, false, -1, 25)).thenThrow(new IllegalArgumentException("Page must be >= 0"));

        mockMvc.perform(get("/fantasy/leagues/7/history?page=-1").principal(auth("ROLE_USER")))
                .andExpect(status().isBadRequest());
    }
}
