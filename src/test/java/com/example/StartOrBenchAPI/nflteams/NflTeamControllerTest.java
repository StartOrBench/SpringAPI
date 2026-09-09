package com.example.StartOrBenchAPI.nflteams;

import com.example.StartOrBenchAPI.security.JwtUtil;
import com.example.StartOrBenchAPI.nflteams.dto.NflTeamDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NflTeamController.class)
@AutoConfigureMockMvc(addFilters = false)
class NflTeamControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private NflTeamRepository repo;

    @MockitoBean
    private JwtUtil jwtUtil;

    private NflTeamDto sampleTeam() {
        return new NflTeamDto(
                "KC", UUID.randomUUID(), "Kansas City", "Chiefs", "Kansas City Chiefs",
                "AFC", "West", 6, "Andy Reid",
                "Matt Nagy", "Steve Spagnuolo", "Dave Toub",
                "West Coast", "4-3",
                "#E31837", "#FFB81C", null, null,
                "https://example.com/kc.png"
        );
    }

    @Test
    void getByTeamKey_found_returns200() throws Exception {
        // Controller uppercases the key before calling repo
        when(repo.findByTeamKey("KC")).thenReturn(Optional.of(sampleTeam()));

        mockMvc.perform(get("/teams/kc"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.teamKey").value("KC"))
                .andExpect(jsonPath("$.fullName").value("Kansas City Chiefs"))
                .andExpect(jsonPath("$.conference").value("AFC"));
    }

    @Test
    void getByTeamKey_notFound_returns404() throws Exception {
        when(repo.findByTeamKey("XX")).thenReturn(Optional.empty());

        mockMvc.perform(get("/teams/xx"))
                .andExpect(status().isNotFound());
    }
}
