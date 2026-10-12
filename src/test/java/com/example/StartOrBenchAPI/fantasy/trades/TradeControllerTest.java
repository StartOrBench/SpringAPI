package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.fantasy.trades.dto.ProposeTradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeItemDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(TradeController.class)
@AutoConfigureMockMvc(addFilters = false)
class TradeControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private TradeService service;
    @MockitoBean private JwtUtil jwtUtil;

    private static final UUID USER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TRADE = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    private static final UUID TEAM_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID TEAM_B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    private Authentication auth(String... roles) {
        return new UsernamePasswordAuthenticationToken(
                USER.toString(), null, Arrays.stream(roles).map(SimpleGrantedAuthority::new).toList());
    }

    private TradeDto trade(TradeStatus status) {
        return new TradeDto(TRADE, 7L, TEAM_A, "Team A", TEAM_B, "Team B", status, "swap?", OffsetDateTime.now(), null, null,
                List.of(new TradeItemDto(TEAM_A, PLAYER, null, "Alpha One", "RB")));
    }

    private String body() {
        return "{\"recipientTeamId\": \"" + TEAM_B + "\", \"give\": {\"playerIds\": [\"" + PLAYER + "\"]}, \"message\": \"swap?\"}";
    }

    @Test
    void propose_valid_returns201WithTheTrade() throws Exception {
        when(service.propose(eq(7L), eq(USER), any(ProposeTradeDto.class))).thenReturn(trade(TradeStatus.PENDING));

        mockMvc.perform(post("/fantasy/leagues/7/trades").principal(auth("ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.tradeId").value(TRADE.toString()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.proposerTeamName").value("Team A"))
                .andExpect(jsonPath("$.items[0].name").value("Alpha One"))
                .andExpect(jsonPath("$.items[0].fromTeamId").value(TEAM_A.toString()));
    }

    @Test
    void propose_missingRecipientOrOverlongMessage_returns400() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/trades").principal(auth("ROLE_USER"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"give\": {\"playerIds\": []}}")).andExpect(status().isBadRequest());
        mockMvc.perform(post("/fantasy/leagues/7/trades").principal(auth("ROLE_USER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"recipientTeamId\": \"" + TEAM_B + "\", \"message\": \"" + "x".repeat(501) + "\"}"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void propose_malformedIds_returns400() throws Exception {
        mockMvc.perform(post("/fantasy/leagues/7/trades").principal(auth("ROLE_USER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"recipientTeamId\": \"" + TEAM_B + "\", \"give\": {\"playerIds\": [\"nope\"]}}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void propose_serviceRejects_passesThroughStatus() throws Exception {
        when(service.propose(eq(7L), eq(USER), any())).thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "draft running"));

        mockMvc.perform(post("/fantasy/leagues/7/trades").principal(auth("ROLE_USER"))
                        .contentType(MediaType.APPLICATION_JSON).content(body()))
                .andExpect(status().isConflict());
    }

    @Test
    void list_passesFiltersAndDefaults() throws Exception {
        when(service.list(7L, "PENDING", 1, 10)).thenReturn(List.of(trade(TradeStatus.PENDING)));

        mockMvc.perform(get("/fantasy/leagues/7/trades?status=PENDING&page=1&size=10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].status").value("PENDING"));
        mockMvc.perform(get("/fantasy/leagues/7/trades")).andExpect(status().isOk());
        verify(service).list(7L, null, 0, 25);
    }

    @Test
    void list_badStatus_passesThrough400() throws Exception {
        when(service.list(7L, "NOPE", 0, 25)).thenThrow(new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown status"));

        mockMvc.perform(get("/fantasy/leagues/7/trades?status=NOPE")).andExpect(status().isBadRequest());
    }

    @Test
    void get_returnsTheTradeAndTellsServiceWhoAsks() throws Exception {
        when(service.get(TRADE, USER, false)).thenReturn(trade(TradeStatus.PENDING));

        mockMvc.perform(get("/fantasy/trades/" + TRADE).principal(auth("ROLE_USER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("swap?"));
    }

    @Test
    void get_notATradeUuid_returns400() throws Exception {
        mockMvc.perform(get("/fantasy/trades/not-a-uuid").principal(auth("ROLE_USER"))).andExpect(status().isBadRequest());
    }

    @Test
    void get_outsider_passesThrough404() throws Exception {
        when(service.get(TRADE, USER, false)).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "Trade not found"));

        mockMvc.perform(get("/fantasy/trades/" + TRADE).principal(auth("ROLE_USER"))).andExpect(status().isNotFound());
    }

    @Test
    void accept_decline_cancel_reverse_callTheMatchingServiceMethod() throws Exception {
        when(service.accept(TRADE, USER, false)).thenReturn(trade(TradeStatus.ACCEPTED));
        when(service.decline(TRADE, USER, false)).thenReturn(trade(TradeStatus.DECLINED));
        when(service.cancel(TRADE, USER, false)).thenReturn(trade(TradeStatus.CANCELLED));
        when(service.reverse(TRADE, USER, false)).thenReturn(trade(TradeStatus.REVERSED));

        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/accept").principal(auth("ROLE_USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("ACCEPTED"));
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/decline").principal(auth("ROLE_USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("DECLINED"));
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/cancel").principal(auth("ROLE_USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELLED"));
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/reverse").principal(auth("ROLE_USER")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("REVERSED"));
    }

    @Test
    void actions_flagAdmins() throws Exception {
        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/reverse").principal(auth("ROLE_ADMIN")));

        verify(service).reverse(TRADE, USER, true);
    }

    @Test
    void accept_wrongParty_passesThrough403() throws Exception {
        when(service.accept(TRADE, USER, false)).thenThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "not yours"));

        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/accept").principal(auth("ROLE_USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void reverse_cantBeUndone_passesThrough409() throws Exception {
        when(service.reverse(TRADE, USER, false)).thenThrow(new ResponseStatusException(HttpStatus.CONFLICT, "undo trade X first"));

        mockMvc.perform(post("/fantasy/trades/" + TRADE + "/reverse").principal(auth("ROLE_USER")))
                .andExpect(status().isConflict());
    }
}
