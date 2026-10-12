package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.SetLineupDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(FantasyLineupController.class)
@AutoConfigureMockMvc(addFilters = false)
class FantasyLineupControllerTest {

    @Autowired private MockMvc mockMvc;

    @MockitoBean private FantasyLineupService service;
    @MockitoBean private JwtUtil jwtUtil;

    private static final UUID TEAM = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID QB1 = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    private RosterPlayerDto starterQb() {
        return new RosterPlayerDto(11, TEAM, QB1, null, true, OffsetDateTime.now(), OffsetDateTime.now(),
                "Pat Mahomes", "QB", "KC");
    }

    @Test
    void setLineup_valid_returnsTheRosterWithStartersFlagged() throws Exception {
        when(service.setLineup(eq(TEAM), any(SetLineupDto.class))).thenReturn(List.of(starterQb()));

        mockMvc.perform(put("/fantasy/rosters/" + TEAM + "/lineup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerIds\": [\"" + QB1 + "\"], \"defIds\": []}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].playerName").value("Pat Mahomes"))
                .andExpect(jsonPath("$[0].position").value("QB"))
                .andExpect(jsonPath("$[0].isStarter").value(true));
    }

    @Test
    void setLineup_passesTheListsThrough() throws Exception {
        mockMvc.perform(put("/fantasy/rosters/" + TEAM + "/lineup").contentType(MediaType.APPLICATION_JSON)
                .content("{\"playerIds\": [\"" + QB1 + "\"]}"));

        verify(service).setLineup(TEAM, new SetLineupDto(List.of(QB1), null));
    }

    @Test
    void setLineup_emptyBody_isAllowedAndMeansBenchEveryone() throws Exception {
        mockMvc.perform(put("/fantasy/rosters/" + TEAM + "/lineup").contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isOk());

        verify(service).setLineup(TEAM, new SetLineupDto(null, null));
    }

    @Test
    void setLineup_malformedIds_returns400() throws Exception {
        mockMvc.perform(put("/fantasy/rosters/" + TEAM + "/lineup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerIds\": [\"nope\"]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void setLineup_notATeamUuid_returns400() throws Exception {
        mockMvc.perform(put("/fantasy/rosters/not-a-uuid/lineup").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void setLineup_serviceRejectsLineup_passesThroughStatus() throws Exception {
        when(service.setLineup(eq(TEAM), any())).thenThrow(
                new ResponseStatusException(HttpStatus.BAD_REQUEST, "Too many QBs"));

        mockMvc.perform(put("/fantasy/rosters/" + TEAM + "/lineup").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playerIds\": [\"" + QB1 + "\"]}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void setLineup_importedLeague_passesThrough409() throws Exception {
        when(service.setLineup(eq(TEAM), any())).thenThrow(
                new ResponseStatusException(HttpStatus.CONFLICT, "set on their provider"));

        mockMvc.perform(put("/fantasy/rosters/" + TEAM + "/lineup").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isConflict());
    }
}
