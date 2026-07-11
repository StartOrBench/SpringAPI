package com.example.StartOrBenchAPI.nflteams;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.nflteams.dto.NflTeamDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NflTeamRepositoryTest {

    @Mock
    private JdbcTemplate jdbc;

    @Mock
    private SqlLoader sqlLoader;

    private NflTeamRepository repo;

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new NflTeamRepository(jdbc, sqlLoader);
    }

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
    void findByTeamKey_found_returnsTeam() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("KC")))
                .thenReturn(List.of(sampleTeam()));

        Optional<NflTeamDto> result = repo.findByTeamKey("KC");

        assertThat(result).isPresent();
        assertThat(result.get().teamKey()).isEqualTo("KC");
        assertThat(result.get().fullName()).isEqualTo("Kansas City Chiefs");
        assertThat(result.get().conference()).isEqualTo("AFC");
    }

    @Test
    void findByTeamKey_notFound_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq("XX")))
                .thenReturn(List.of());

        Optional<NflTeamDto> result = repo.findByTeamKey("XX");

        assertThat(result).isEmpty();
    }
}
