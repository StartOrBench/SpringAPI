package com.example.StartOrBenchAPI.fantasy.leagues;

import java.math.BigDecimal;
import com.example.StartOrBenchAPI.fantasy.draft.DraftRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.CreateLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.LeagueUpdateDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.NewLeagueDto;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.UpdateLeagueDto;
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
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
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

    @Mock
    private LeagueEventRepository eventRepo;

    @Mock
    private DraftRepository draftRepo;

    private LeagueService service;

    private static final UUID COMMISSIONER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        service = new LeagueService(leagueRepo, teamInfoRepo, scoringEngine, eventRepo, draftRepo);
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
        return new FantasyLeagueDto(42L, null, "SOB", COMMISSIONER_ID, 2026, "Test League", Visibility.PRIVATE, JoinPolicy.COMMISSIONER_INVITE, 15, 12, null, null, null, NOW, NOW);
    }

    @Test
    void createNewLeague_createsLeagueAndCommissionerTeam() {
        when(leagueRepo.createNewLeague(org.mockito.ArgumentMatchers.any(NewLeagueDto.class)))
                .thenReturn(Optional.of(league()));
        when(teamInfoRepo.createTeam(42L, COMMISSIONER_ID, "Commissioner's Team"))
                .thenReturn(Optional.of(new TeamInfoDto(
                        TEAM_ID, COMMISSIONER_ID, 42L, BigDecimal.ZERO, 0, 0, "Commissioner's Team", "commissioner"
                )));

        Optional<FantasyLeagueDto> result = service.createNewLeague(COMMISSIONER_ID, request());

        assertThat(result).contains(league());
        verify(teamInfoRepo).createTeam(42L, COMMISSIONER_ID, "Commissioner's Team");

        ArgumentCaptor<NewLeagueDto> leagueCaptor = ArgumentCaptor.forClass(NewLeagueDto.class);
        verify(leagueRepo).createNewLeague(leagueCaptor.capture());
        assertThat(leagueCaptor.getValue().commissionerId()).isEqualTo(COMMISSIONER_ID);
        assertThat(leagueCaptor.getValue().maxRosterSize()).isPositive();

        verify(eventRepo).record(eq(42L), eq(LeagueEventType.LEAGUE_CREATED), eq(COMMISSIONER_ID),
                eq(COMMISSIONER_ID), eq(false), any());
    }

    @Test
    void createNewLeague_teamCreationFails_throwsSoTransactionCanRollBack() {
        when(leagueRepo.createNewLeague(org.mockito.ArgumentMatchers.any(NewLeagueDto.class)))
                .thenReturn(Optional.of(league()));
        when(teamInfoRepo.createTeam(42L, COMMISSIONER_ID, "Commissioner's Team"))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createNewLeague(COMMISSIONER_ID, request()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("commissioner team");
    }

    // ---- updateLeague / deleteLeague ----

    private FantasyLeagueDto leagueWith(String provider, Integer currentWeek) {
        return new FantasyLeagueDto(42L, null, provider, COMMISSIONER_ID, 2026, "Test League",
                Visibility.PRIVATE, JoinPolicy.COMMISSIONER_INVITE, 15, 12, currentWeek, null, null, NOW, NOW);
    }

    private UpdateLeagueDto update(String name, Integer numTeams, RosterPreset roster, ScoringPreset scoring) {
        return new UpdateLeagueDto(name, numTeams, null, null, roster, scoring);
    }

    private void assertStatus(Throwable t, HttpStatus expected) {
        assertThat(t).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) t).getStatusCode()).isEqualTo(expected);
    }

    @Test
    void updateLeague_nameOnly_stripsNameAndLeavesRulesUntouched() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        when(leagueRepo.updateLeague(org.mockito.ArgumentMatchers.eq(42L), any())).thenReturn(Optional.of(league()));

        service.updateLeague(42L, update("  New Name ", null, null, null));

        ArgumentCaptor<LeagueUpdateDto> captor = ArgumentCaptor.forClass(LeagueUpdateDto.class);
        verify(leagueRepo).updateLeague(org.mockito.ArgumentMatchers.eq(42L), captor.capture());
        assertThat(captor.getValue().leagueName()).isEqualTo("New Name");
        assertThat(captor.getValue().rulesJson()).isNull();
        assertThat(captor.getValue().maxRosterSize()).isNull();
    }

    @Test
    void updateLeague_presets_rebuildRulesAndRosterSize() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", 0)));
        when(leagueRepo.updateLeague(org.mockito.ArgumentMatchers.eq(42L), any())).thenReturn(Optional.of(league()));

        service.updateLeague(42L, update(null, null, RosterPreset.SUPERFLEX, ScoringPreset.HALF_PPR));

        ArgumentCaptor<LeagueUpdateDto> captor = ArgumentCaptor.forClass(LeagueUpdateDto.class);
        verify(leagueRepo).updateLeague(org.mockito.ArgumentMatchers.eq(42L), captor.capture());
        assertThat(captor.getValue().rulesJson()).isNotNull();
        assertThat(captor.getValue().maxRosterSize()).isEqualTo(captor.getValue().rulesJson().roster().maxRosterSize());
    }

    @Test
    void updateLeague_noSuchLeague_404() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateLeague(42L, update("x", null, null, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void updateLeague_importedLeague_409() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("sleeper", null)));

        assertThatThrownBy(() -> service.updateLeague(42L, update("x", null, null, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(leagueRepo, never()).updateLeague(any(), any());
    }

    @Test
    void updateLeague_onlyOnePreset_400() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));

        assertThatThrownBy(() -> service.updateLeague(42L, update(null, null, RosterPreset.STANDARD, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void updateLeague_rulesAfterSeasonStarted_409() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", 3)));

        assertThatThrownBy(() -> service.updateLeague(42L,
                update(null, null, RosterPreset.STANDARD, ScoringPreset.FULL_PPR)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(leagueRepo, never()).updateLeague(any(), any());
    }

    @Test
    void updateLeague_renameAfterSeasonStarted_isAllowed() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", 3)));
        when(leagueRepo.updateLeague(org.mockito.ArgumentMatchers.eq(42L), any())).thenReturn(Optional.of(league()));

        assertThat(service.updateLeague(42L, update("New Name", null, null, null))).isNotNull();
    }

    @Test
    void updateLeague_numTeamsBelowCurrentTeams_409() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        when(leagueRepo.countTeams(42L)).thenReturn(8);

        assertThatThrownBy(() -> service.updateLeague(42L, update(null, 6, null, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(leagueRepo, never()).updateLeague(any(), any());
    }

    @Test
    void updateLeague_numTeamsEqualToCurrentTeams_isAllowed() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        when(leagueRepo.countTeams(42L)).thenReturn(8);
        when(leagueRepo.updateLeague(org.mockito.ArgumentMatchers.eq(42L), any())).thenReturn(Optional.of(league()));

        assertThat(service.updateLeague(42L, update(null, 8, null, null))).isNotNull();
    }

    @Test
    void deleteLeague_deleted_returnsNormally() {
        when(leagueRepo.deleteLeague(42L)).thenReturn(true);

        service.deleteLeague(42L);

        verify(leagueRepo).deleteLeague(42L);
    }

    @Test
    void deleteLeague_noSuchLeague_404() {
        when(leagueRepo.deleteLeague(42L)).thenReturn(false);

        assertThatThrownBy(() -> service.deleteLeague(42L))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    // ---- changes locked once the draft has started ----

    @Test
    void updateLeague_numTeamsChangeAfterDraftStarted_409() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        when(draftRepo.isDraftStarted(42L)).thenReturn(true);

        assertThatThrownBy(() -> service.updateLeague(42L, update(null, 14, null, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(leagueRepo, never()).updateLeague(any(), any());
    }

    @Test
    void updateLeague_sameNumTeamsAfterDraftStarted_isAllowed() {
        // an unchanged team count isn't a change, so the draft isn't even consulted
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        when(leagueRepo.countTeams(42L)).thenReturn(12);
        when(leagueRepo.updateLeague(org.mockito.ArgumentMatchers.eq(42L), any())).thenReturn(Optional.of(league()));

        assertThat(service.updateLeague(42L, update(null, 12, null, null))).isNotNull();
    }

    @Test
    void updateLeague_rulesAfterDraftStarted_409() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        when(draftRepo.isDraftStarted(42L)).thenReturn(true);

        assertThatThrownBy(() -> service.updateLeague(42L,
                update(null, null, RosterPreset.SUPERFLEX, ScoringPreset.FULL_PPR)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(leagueRepo, never()).updateLeague(any(), any());
    }

    @Test
    void updateLeague_renameAfterDraftStarted_isAllowed() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        when(leagueRepo.updateLeague(org.mockito.ArgumentMatchers.eq(42L), any())).thenReturn(Optional.of(league()));

        assertThat(service.updateLeague(42L, update("New Name", null, null, null))).isNotNull();
    }
}
