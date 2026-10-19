package com.example.StartOrBenchAPI.fantasy.invites;

import com.example.StartOrBenchAPI.fantasy.invites.dto.LeagueInviteDto;
import com.example.StartOrBenchAPI.fantasy.invites.dto.PendingInviteDto;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(LeagueInviteController.class)
@AutoConfigureMockMvc(addFilters = false)
class LeagueInviteControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private LeagueInviteService service;
    @MockitoBean private LeagueInviteRepository repo;
    @MockitoBean private JwtUtil jwtUtil;

    private static final UUID USER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID INVITEE = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID INVITE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    private void loginAs(UUID user) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(user.toString(), null));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private LeagueInviteDto invite() {
        return new LeagueInviteDto(INVITE, 7L, INVITEE, "bob", USER, InviteStatus.PENDING, OffsetDateTime.now(), null);
    }

    @Test
    void invite_valid_returns201WithInviteAndNoEmail() throws Exception {
        loginAs(USER);
        when(service.invite(7L, USER, "bob@x.com")).thenReturn(invite());

        mockMvc.perform(post("/fantasy/leagues/7/invites").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"bob@x.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.inviteId").value(INVITE.toString()))
                .andExpect(jsonPath("$.invitedUsername").value("bob"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.email").doesNotExist());
    }

    @Test
    void invite_malformedOrBlankEmail_returns400() throws Exception {
        loginAs(USER);

        mockMvc.perform(post("/fantasy/leagues/7/invites").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"not-an-email\"}")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/fantasy/leagues/7/invites").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void invite_serviceRejects_passesThroughStatus() throws Exception {
        loginAs(USER);
        when(service.invite(7L, USER, "bob@x.com"))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "The league is full"));

        mockMvc.perform(post("/fantasy/leagues/7/invites").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"bob@x.com\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void listForLeague_returnsInvites() throws Exception {
        when(repo.findByLeague(7L)).thenReturn(List.of(invite()));

        mockMvc.perform(get("/fantasy/leagues/7/invites"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].invitedUsername").value("bob"));
    }

    @Test
    void revoke_returns204() throws Exception {
        loginAs(USER);

        mockMvc.perform(delete("/fantasy/leagues/7/invites/" + INVITE)).andExpect(status().isNoContent());

        verify(service).revoke(7L, INVITE, USER);
    }

    @Test
    void myPendingInvites_returnsCallersInvites() throws Exception {
        loginAs(INVITEE);
        when(repo.findPendingForUser(INVITEE)).thenReturn(List.of(
                new PendingInviteDto(INVITE, 7L, "Test League", "carol", OffsetDateTime.now())));

        mockMvc.perform(get("/fantasy/invites"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].leagueName").value("Test League"))
                .andExpect(jsonPath("$[0].invitedByUsername").value("carol"));
    }

    @Test
    void accept_valid_returnsNewTeam() throws Exception {
        loginAs(INVITEE);
        when(service.accept(INVITE, INVITEE, "Bobs Team")).thenReturn(
                new TeamInfoDto(UUID.randomUUID(), INVITEE, 7L, BigDecimal.ZERO, 0, 0, "Bobs Team", "bob"));

        mockMvc.perform(post("/fantasy/invites/" + INVITE + "/accept").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamName\": \"Bobs Team\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamName").value("Bobs Team"))
                .andExpect(jsonPath("$.leagueId").value(7));
    }

    @Test
    void accept_blankTeamName_returns400() throws Exception {
        loginAs(INVITEE);

        mockMvc.perform(post("/fantasy/invites/" + INVITE + "/accept").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamName\": \"  \"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void accept_unknownInvite_returns404() throws Exception {
        loginAs(INVITEE);
        when(service.accept(eq(INVITE), eq(INVITEE), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Invite not found"));

        mockMvc.perform(post("/fantasy/invites/" + INVITE + "/accept").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamName\": \"Team\"}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void decline_returns204() throws Exception {
        loginAs(INVITEE);

        mockMvc.perform(post("/fantasy/invites/" + INVITE + "/decline")).andExpect(status().isNoContent());

        verify(service).decline(INVITE, INVITEE);
    }

    @Test
    void decline_notPending_returns409() throws Exception {
        loginAs(INVITEE);
        doThrow(new ResponseStatusException(HttpStatus.CONFLICT, "Invite is already ACCEPTED"))
                .when(service).decline(INVITE, INVITEE);

        mockMvc.perform(post("/fantasy/invites/" + INVITE + "/decline")).andExpect(status().isConflict());
    }
}
