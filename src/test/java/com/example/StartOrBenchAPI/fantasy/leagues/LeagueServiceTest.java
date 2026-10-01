package com.example.StartOrBenchAPI.fantasy.leagues;

import java.math.BigDecimal;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.ScoringEngine;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.RosterPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.ScoringPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeagueServiceTest {

    @Mock
    private FantasyLeagueRepository leagueRepo;

    @Mock
    private TeamInfoRepository teamInfoRepo;

    @Mock
    private ScoringEngine scoringEngine;

    private LeagueService service;

    private static final UUID COMMISSIONER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        service = new LeagueService(leagueRepo, teamInfoRepo, scoringEngine);
    }

    private CreateLeagueDto request() {
        return new CreateLeagueDto(
                "Test League",
                2026,
                12,
                "Commissioner's Team",
                Visibility.PRIVATE,
                JoinPolicy.COMMISSIONER_INVITE,
                RosterPreset.STANDARD,
                ScoringPreset.FULL_PPR
        );
    }

    private FantasyLeagueDto league() {
        return new FantasyLeagueDto(42L, null, "SOB", 2026, "Test League", 15, 12, null, null, NOW, NOW);
    }

    @Test
    void createNewLeague_createsLeagueAndCommissionerTeam() {
        when(leagueRepo.createNewLeague(org.mockito.ArgumentMatchers.any(NewLeagueDto.class)))
                .thenReturn(Optional.of(league()));
        when(teamInfoRepo.createCommissionerTeam(42L, COMMISSIONER_ID, "Commissioner's Team"))
                .thenReturn(Optional.of(new TeamInfoDto(
                        TEAM_ID, COMMISSIONER_ID, 42L, BigDecimal.ZERO, 0, 0, "Commissioner's Team", "commissioner"
                )));

        Optional<FantasyLeagueDto> result = service.createNewLeague(COMMISSIONER_ID, request());

        assertThat(result).contains(league());
        verify(teamInfoRepo).createCommissionerTeam(42L, COMMISSIONER_ID, "Commissioner's Team");

        ArgumentCaptor<NewLeagueDto> leagueCaptor = ArgumentCaptor.forClass(NewLeagueDto.class);
        verify(leagueRepo).createNewLeague(leagueCaptor.capture());
        assertThat(leagueCaptor.getValue().commissionerId()).isEqualTo(COMMISSIONER_ID);
        assertThat(leagueCaptor.getValue().maxRosterSize()).isPositive();
    }

    @Test
    void createNewLeague_teamCreationFails_throwsSoTransactionCanRollBack() {
        when(leagueRepo.createNewLeague(org.mockito.ArgumentMatchers.any(NewLeagueDto.class)))
                .thenReturn(Optional.of(league()));
        when(teamInfoRepo.createCommissionerTeam(42L, COMMISSIONER_ID, "Commissioner's Team"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createNewLeague(COMMISSIONER_ID, request()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("commissioner team");
    }
}
