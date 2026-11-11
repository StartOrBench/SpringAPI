package com.example.StartOrBenchAPI.injuries;

import com.example.StartOrBenchAPI.injuries.dto.InjuryDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(InjuryController.class)
@AutoConfigureMockMvc(addFilters = false)
class InjuryControllerTest {

    @Autowired private MockMvc mockMvc;
    @MockitoBean private InjuryService service;
    @MockitoBean private JwtUtil jwtUtil;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private static final String ROW = """
            {"injury_id": 12345, "player_id": "%s", "status": "Questionable",
             "short_news": "Limited in practice", "long_news": "Was limited Wednesday with an ankle injury.",
             "source": "espn"}""".formatted(PLAYER_ID);

    private org.springframework.test.web.servlet.ResultActions postBatch(String body) throws Exception {
        return mockMvc.perform(post("/injuries/batch").contentType(MediaType.APPLICATION_JSON).content(body));
    }

    @Test
    void postBatch_bindsEveryField_andReturnsCount() throws Exception {
        when(service.updateInjuries(anyList())).thenReturn(1);

        postBatch("[" + ROW + "]")
                .andExpect(status().isOk())
                .andExpect(content().string("1"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<InjuryDto>> rows = ArgumentCaptor.forClass(List.class);
        verify(service).updateInjuries(rows.capture());
        assertThat(rows.getValue()).containsExactly(new InjuryDto(12345L, PLAYER_ID, "Questionable",
                "Limited in practice", "Was limited Wednesday with an ankle injury.", "espn"));
    }

    @Test
    void postBatch_optionalFieldsMayBeOmitted() throws Exception {
        when(service.updateInjuries(anyList())).thenReturn(1);

        postBatch("[{\"injury_id\": 1, \"player_id\": \"" + PLAYER_ID + "\", \"status\": \"Out\"}]")
                .andExpect(status().isOk());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<InjuryDto>> rows = ArgumentCaptor.forClass(List.class);
        verify(service).updateInjuries(rows.capture());
        assertThat(rows.getValue()).containsExactly(new InjuryDto(1L, PLAYER_ID, "Out", null, null, null));
    }

    @Test
    void postBatch_acceptsCamelCaseAliases() throws Exception {
        when(service.updateInjuries(anyList())).thenReturn(1);

        postBatch("[{\"injuryId\": 7, \"playerId\": \"" + PLAYER_ID + "\", \"status\": \"Out\", \"shortNews\": \"s\", \"longNews\": \"l\"}]")
                .andExpect(status().isOk());

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<InjuryDto>> rows = ArgumentCaptor.forClass(List.class);
        verify(service).updateInjuries(rows.capture());
        assertThat(rows.getValue()).containsExactly(new InjuryDto(7L, PLAYER_ID, "Out", "s", "l", null));
    }

    @Test
    void postBatch_emptyList_returns400() throws Exception {
        postBatch("[]").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postBatch_missingInjuryId_returns400() throws Exception {
        postBatch("[" + ROW.replace("\"injury_id\": 12345, ", "") + "]").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postBatch_missingPlayerId_returns400() throws Exception {
        postBatch("[" + ROW.replace("\"player_id\": ", "\"ignored\": ") + "]").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postBatch_missingStatus_returns400() throws Exception {
        postBatch("[" + ROW.replace("\"status\": ", "\"ignored\": ") + "]").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postBatch_invalidPlayerUuid_returns400() throws Exception {
        postBatch("[" + ROW.replace(PLAYER_ID.toString(), "not-a-uuid") + "]").andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postBatch_unknownPlayer_returns400() throws Exception {
        when(service.updateInjuries(anyList())).thenThrow(new DataIntegrityViolationException("fk player_id"));

        postBatch("[" + ROW + "]").andExpect(status().isBadRequest());
    }
}
