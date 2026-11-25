package com.example.StartOrBenchAPI.fantasy.draft;

import com.example.StartOrBenchAPI.fantasy.draft.dto.AvailablePlayerDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftOrderEntryDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftPickDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftStateDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.MakePickDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Arrays;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(DraftController.class)
@AutoConfigureMockMvc(addFilters = false)
class DraftControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private DraftService service;
    @MockitoBean private JwtUtil jwtUtil;

    private static final UUID USER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TEAM_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000f1");

    private Authentication auth(String... roles) {
        return new UsernamePasswordAuthenticationToken(
                USER.toString(), null, Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList());
    }

    private void loginAs() {
        SecurityContextHolder.getContext().setAuthentication(auth("ROLE_USER"));
    }

    @AfterEach
    void clearContext() {
        SecurityContextHolder.clearContext();
    }

    private DraftDto draft(DraftStatus status) {
        return new DraftDto(3L, 7L, DraftType.SNAKE, status, 15, null, OffsetDateTime.now(), null, null);
    }

    @Test
    void create_valid_returns201() throws Exception {
        when(service.createDraft(eq(7L), any())).thenReturn(draft(DraftStatus.NOT_STARTED));

        mockMvc.perform(post("/fantasy/leagues/7/draft").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftType\": \"SNAKE\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.draftType").value("SNAKE"))
                .andExpect(jsonPath("$.status").value("NOT_STARTED"))
                .andExpect(jsonPath("$.rounds").value(15));
    }

    @Test
    void create_unknownOrMissingType_returns400() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/draft").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftType\": \"AUCTION\"}")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/fantasy/leagues/7/draft").contentType(MediaType.APPLICATION_JSON)
                        .content("{}")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void create_alreadyExists_passesThrough409() throws Exception {
        when(service.createDraft(eq(7L), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "This league already has a draft"));

        mockMvc.perform(post("/fantasy/leagues/7/draft").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"draftType\": \"LINEAR\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void delete_returns204() throws Exception {
        mockMvc.perform(delete("/fantasy/leagues/7/draft")).andExpect(status().isNoContent());

        verify(service).deleteDraft(7L);
    }

    @Test
    void setOrder_valid_returnsOrder() throws Exception {
        when(service.setOrder(7L, List.of(TEAM_A))).thenReturn(List.of(new DraftOrderEntryDto(1, TEAM_A, "A", "a")));

        mockMvc.perform(put("/fantasy/leagues/7/draft/order").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamIds\": [\"" + TEAM_A + "\"]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].slot").value(1))
                .andExpect(jsonPath("$[0].teamName").value("A"));
    }

    @Test
    void setOrder_emptyOrNotUuids_returns400() throws Exception {
        mockMvc.perform(put("/fantasy/leagues/7/draft/order").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamIds\": []}")).andExpect(status().isBadRequest());
        mockMvc.perform(put("/fantasy/leagues/7/draft/order").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"teamIds\": [\"nope\"]}")).andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void randomize_returnsOrder() throws Exception {
        when(service.randomizeOrder(7L)).thenReturn(List.of(new DraftOrderEntryDto(1, TEAM_A, "A", "a")));

        mockMvc.perform(post("/fantasy/leagues/7/draft/order/randomize"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].teamId").value(TEAM_A.toString()));
    }

    @Test
    void start_returnsInProgressDraft() throws Exception {
        loginAs();
        when(service.startDraft(7L, USER)).thenReturn(draft(DraftStatus.IN_PROGRESS));

        mockMvc.perform(post("/fantasy/leagues/7/draft/start"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"));
    }

    @Test
    void start_leagueNotFull_passesThrough409() throws Exception {
        loginAs();
        when(service.startDraft(7L, USER))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "The league needs all 12 teams"));

        mockMvc.perform(post("/fantasy/leagues/7/draft/start")).andExpect(status().isConflict());
    }

    @Test
    void state_defaultsAfterPickToZero() throws Exception {
        when(service.getState(7L, 0)).thenReturn(new DraftStateDto(draft(DraftStatus.IN_PROGRESS), List.of(),
                new DraftPickDto(1, 1, 1, TEAM_A, "A", null, null, null, null, null, null), List.of()));

        mockMvc.perform(get("/fantasy/leagues/7/draft"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.draft.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.currentPick.pickNo").value(1));
    }

    @Test
    void state_passesAfterPick() throws Exception {
        when(service.getState(7L, 40)).thenReturn(new DraftStateDto(draft(DraftStatus.IN_PROGRESS), List.of(), null, List.of()));

        mockMvc.perform(get("/fantasy/leagues/7/draft?afterPick=40")).andExpect(status().isOk());

        verify(service).getState(7L, 40);
    }

    @Test
    void state_noDraft_returns404() throws Exception {
        when(service.getState(7L, 0)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Draft not found"));

        mockMvc.perform(get("/fantasy/leagues/7/draft")).andExpect(status().isNotFound());
    }

    @Test
    void available_passesFiltersAndDefaults() throws Exception {
        when(service.available(7L, "RB", 1, 10)).thenReturn(List.of(
                new AvailablePlayerDto(PLAYER, null, "Bijan Robinson", "RB", "ATL", new BigDecimal("300.5"), "Questionable")));

        mockMvc.perform(get("/fantasy/leagues/7/draft/available?position=RB&page=1&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Bijan Robinson"))
                .andExpect(jsonPath("$[0].lastSeasonPoints").value(300.5))
                .andExpect(jsonPath("$[0].injuryStatus").value("Questionable"));

        mockMvc.perform(get("/fantasy/leagues/7/draft/available")).andExpect(status().isOk());
        verify(service).available(7L, null, 0, 25);
    }

    @Test
    void available_badPosition_passesThrough400() throws Exception {
        when(service.available(7L, "OL", 0, 25)).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown position"));

        mockMvc.perform(get("/fantasy/leagues/7/draft/available?position=OL")).andExpect(status().isBadRequest());
    }

    @Test
    void pick_valid_returnsPickAndTellsServiceWhoAndWhetherAdmin() throws Exception {
        when(service.makePick(eq(7L), eq(USER), eq(false), any(MakePickDto.class))).thenReturn(
                new DraftPickDto(4, 1, 4, TEAM_A, "A", PLAYER, null, "Pat Mahomes", "QB", USER, OffsetDateTime.now()));

        mockMvc.perform(post("/fantasy/leagues/7/draft/picks").principal(auth("ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"playerId\": \"" + PLAYER + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pickNo").value(4))
                .andExpect(jsonPath("$.name").value("Pat Mahomes"));
    }

    @Test
    void pick_admin_isFlaggedAsAdmin() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/draft/picks").principal(auth("ROLE_ADMIN"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"playerId\": \"" + PLAYER + "\"}"));

        verify(service).makePick(eq(7L), eq(USER), eq(true), any(MakePickDto.class));
    }

    @Test
    void pick_notYourTurn_passesThrough403() throws Exception {
        when(service.makePick(eq(7L), eq(USER), eq(false), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "It's not your pick"));

        mockMvc.perform(post("/fantasy/leagues/7/draft/picks").principal(auth("ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"playerId\": \"" + PLAYER + "\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void pick_taken_passesThrough409() throws Exception {
        when(service.makePick(eq(7L), eq(USER), eq(false), any()))
                .thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "already drafted"));

        mockMvc.perform(post("/fantasy/leagues/7/draft/picks").principal(auth("ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"playerId\": \"" + PLAYER + "\"}"))
                .andExpect(status().isConflict());
    }
}
