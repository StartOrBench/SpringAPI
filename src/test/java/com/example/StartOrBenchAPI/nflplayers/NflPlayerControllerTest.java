package com.example.StartOrBenchAPI.nflplayers;

import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerSummaryDto;
import com.example.StartOrBenchAPI.security.JwtUtil;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import com.example.StartOrBenchAPI.nflplayers.dto.NflPlayerDto;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NflPlayerController.class)
@AutoConfigureMockMvc(addFilters = false)
class NflPlayerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NflPlayerRepository repo;

    @MockitoBean
    private NflPlayerService service;

    @MockitoBean
    private JwtUtil jwtUtil;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private NflPlayerSummaryDto samplePlayer() {
        return new NflPlayerSummaryDto(
                PLAYER_ID, "Patrick Mahomes", "QB",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, null
        );
    }

    private NflPlayerSummaryDto samplePlayerWithInjury(String status) {
        return new NflPlayerSummaryDto(
                PLAYER_ID, "Patrick Mahomes", "QB",
                BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, BigDecimal.ZERO, status
        );
    }

    @Test
    void getById_found_returns200() throws Exception {
        when(repo.findById(PLAYER_ID, null)).thenReturn(Optional.of(samplePlayer()));

        mockMvc.perform(get("/players/" + PLAYER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Patrick Mahomes"))
                .andExpect(jsonPath("$.position").value("QB"))
                .andExpect(jsonPath("$.injuryStatus").doesNotExist());
    }

    @Test
    void getById_withInjury_includesInjuryStatus() throws Exception {
        when(repo.findById(PLAYER_ID, null)).thenReturn(Optional.of(samplePlayerWithInjury("Questionable")));

        mockMvc.perform(get("/players/" + PLAYER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.injuryStatus").value("Questionable"));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        UUID unknown = UUID.fromString("00000000-0000-0000-0000-000000000099");
        when(repo.findById(unknown, null)).thenReturn(Optional.empty());

        mockMvc.perform(get("/players/" + unknown))
                .andExpect(status().isNotFound());
    }

    @Test
    void getById_invalidUuid_returns400() throws Exception {
        mockMvc.perform(get("/players/not-a-uuid"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void search_byName_returnsMatchingPlayers() throws Exception {
        when(repo.searchByName("mahomes")).thenReturn(List.of(samplePlayer()));

        mockMvc.perform(get("/players").param("name", "mahomes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Patrick Mahomes"));
    }

    @Test
    void search_byName_noMatches_returnsEmptyList() throws Exception {
        when(repo.searchByName("zzz")).thenReturn(List.of());

        mockMvc.perform(get("/players").param("name", "zzz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }

    // the pipeline's shape_player row
    private static final String BATCH_ROW = """
            {"gsis_id": "00-0033873", "sleeper_id": 4046, "espn_id": 3139477, "fantasy_data_id": 18890, "team_key": "KC",
             "number": 15, "first_name": "Patrick", "last_name": "Mahomes", "full_name": "Patrick Mahomes",
             "position": "QB", "pos_category": "OFF", "active": true, "status": "Active", "height": "6'2\\"",
             "weight": 225, "birthdate": "1995-09-17", "experience": 9, "headshot_url": "https://example.com/m.png",
             "college": "Texas Tech", "draft_yr": 2017, "draft_rd": 1, "draft_pick": 10, "draft_team": "KC"}""";

    @Test
    void postPlayerBatch_bindsTheJobsRow() throws Exception {
        when(service.upsertPlayers(anyList())).thenReturn(1);

        mockMvc.perform(post("/players/batch").contentType(MediaType.APPLICATION_JSON).content("[" + BATCH_ROW + "]"))
                .andExpect(status().isOk())
                .andExpect(content().string("1"));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NflPlayerDto>> rows = ArgumentCaptor.forClass(List.class);
        verify(service).upsertPlayers(rows.capture());
        NflPlayerDto got = rows.getValue().get(0);
        assertThat(got.gsisId()).isEqualTo("00-0033873");
        assertThat(got.sleeperId()).isEqualTo(4046L);
        assertThat(got.fantasyDataId()).isEqualTo(18890L);
        assertThat(got.teamKey()).isEqualTo("KC");
        assertThat(got.posCategory()).isEqualTo("OFF");
        assertThat(got.height()).isEqualTo("6'2\"");
        assertThat(got.birthdate()).isEqualTo(LocalDate.of(1995, 9, 17));
        assertThat(got.headshotUrl()).isEqualTo("https://example.com/m.png");
        assertThat(got.draftPick()).isEqualTo(10);
    }

    @Test
    void postPlayerBatch_emptyList_returns400() throws Exception {
        mockMvc.perform(post("/players/batch").contentType(MediaType.APPLICATION_JSON).content("[]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postPlayerBatch_missingGsisId_returns400() throws Exception {
        mockMvc.perform(post("/players/batch").contentType(MediaType.APPLICATION_JSON)
                        .content("[" + BATCH_ROW.replace("\"gsis_id\": ", "\"ignored\": ") + "]"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(service);
    }

    @Test
    void postPlayerBatch_unknownTeam_returns400() throws Exception {
        when(service.upsertPlayers(anyList())).thenThrow(new DataIntegrityViolationException("unknown team_key"));

        mockMvc.perform(post("/players/batch").contentType(MediaType.APPLICATION_JSON).content("[" + BATCH_ROW + "]"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void getAllActive_leavesOutTheWriteOnlyFields() throws Exception {
        when(repo.getActivePlayers()).thenReturn(List.of(new NflPlayerDto(
                PLAYER_ID, "KC", 15, "Patrick", "Mahomes", "Patrick Mahomes", "QB", "OFF", true, "Active", "6'2\"", 225,
                null, 9, null, null, "00-0033873", 4046L, null, null, "Texas Tech", 2017, 1, 10, "KC")));

        mockMvc.perform(get("/players/getAllActive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].teamKey").value("KC"))
                .andExpect(jsonPath("$[0].gsisId").doesNotExist())
                .andExpect(jsonPath("$[0].sleeperId").doesNotExist())
                .andExpect(jsonPath("$[0].college").doesNotExist())
                .andExpect(jsonPath("$[0].draftYr").doesNotExist());
    }

    @Test
    void getAllActive_includesInjuryStatus() throws Exception {
        when(repo.getActivePlayers()).thenReturn(List.of(new NflPlayerDto(
                PLAYER_ID, "KC", 15, "Patrick", "Mahomes", "Patrick Mahomes", "QB", "OFF", true, "Active", "6'2\"", 225,
                null, 9, null, "Questionable", "00-0033873", 4046L, null, null, "Texas Tech", 2017, 1, 10, "KC")));

        mockMvc.perform(get("/players/getAllActive"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].injuryStatus").value("Questionable"));
    }
}
