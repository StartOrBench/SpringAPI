package com.example.StartOrBenchAPI.nflPlayers;

import com.example.StartOrBenchAPI.nflPlayers.dto.NflPlayerDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NflPlayerController.class)
class NflPlayerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NflPlayerRepository repo;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    private NflPlayerDto samplePlayer() {
        return new NflPlayerDto(
                PLAYER_ID, 1234, "KC", 15,
                "Patrick", "Mahomes", "Patrick Mahomes",
                "QB", "OFF", true, "Active",
                "6'3\"", 230, LocalDate.of(1995, 9, 17),
                7, "https://example.com/mahomes.png"
        );
    }

    @Test
    void getById_found_returns200() throws Exception {
        when(repo.findById(PLAYER_ID)).thenReturn(Optional.of(samplePlayer()));

        mockMvc.perform(get("/players/" + PLAYER_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Patrick Mahomes"))
                .andExpect(jsonPath("$.position").value("QB"))
                .andExpect(jsonPath("$.teamKey").value("KC"));
    }

    @Test
    void getById_notFound_returns404() throws Exception {
        UUID unknown = UUID.fromString("00000000-0000-0000-0000-000000000099");
        when(repo.findById(unknown)).thenReturn(Optional.empty());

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
                .andExpect(jsonPath("$[0].fullName").value("Patrick Mahomes"));
    }

    @Test
    void search_byName_noMatches_returnsEmptyList() throws Exception {
        when(repo.searchByName("zzz")).thenReturn(List.of());

        mockMvc.perform(get("/players").param("name", "zzz"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isEmpty());
    }
}
