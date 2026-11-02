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
import com.example.StartOrBenchAPI.fantasy.leagues.dto.JoinCodeDto;
import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.UserDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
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

    @Mock
    private UserRepository userRepo;

    private LeagueService service;

    private static final UUID COMMISSIONER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID TEAM_ID = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID JOINER_ID = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        service = new LeagueService(leagueRepo, teamInfoRepo, scoringEngine, eventRepo, draftRepo, userRepo);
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

    // ---- join code ----

    @Test
    void createOrRotateJoinCode_generatesAndSavesAnEightCharCode() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));

        JoinCodeDto result = service.createOrRotateJoinCode(42L);

        assertThat(result.joinCode()).hasSize(8);
        verify(leagueRepo).setJoinCode(42L, result.joinCode());
    }

    @Test
    void createOrRotateJoinCode_retriesOnCollision() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        org.mockito.Mockito.doThrow(new DuplicateKeyException("dup"))
                .doNothing()
                .when(leagueRepo).setJoinCode(eq(42L), any());

        JoinCodeDto result = service.createOrRotateJoinCode(42L);

        assertThat(result.joinCode()).hasSize(8);
        verify(leagueRepo, org.mockito.Mockito.times(2)).setJoinCode(eq(42L), any());
    }

    @Test
    void createOrRotateJoinCode_noSuchLeague_404() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createOrRotateJoinCode(42L))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void createOrRotateJoinCode_importedLeague_409() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("sleeper", null)));

        assertThatThrownBy(() -> service.createOrRotateJoinCode(42L))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(leagueRepo, never()).setJoinCode(any(), any());
    }

    @Test
    void getJoinCode_returnsStoredCode() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        when(leagueRepo.findJoinCode(42L)).thenReturn(Optional.of("ABCD2345"));

        assertThat(service.getJoinCode(42L).joinCode()).isEqualTo("ABCD2345");
    }

    @Test
    void getJoinCode_noneSet_returnsNull() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));
        when(leagueRepo.findJoinCode(42L)).thenReturn(Optional.empty());

        assertThat(service.getJoinCode(42L).joinCode()).isNull();
    }

    @Test
    void getJoinCode_noSuchLeague_404() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getJoinCode(42L))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void clearJoinCode_ok() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.of(leagueWith("SOB", null)));

        service.clearJoinCode(42L);

        verify(leagueRepo).clearJoinCode(42L);
    }

    @Test
    void clearJoinCode_noSuchLeague_404() {
        when(leagueRepo.findById(42L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.clearJoinCode(42L))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
        verify(leagueRepo, never()).clearJoinCode(any());
    }

    // ---- join by code ----

    @Test
    void joinByCode_success_createsTeamAndRecordsEvent() {
        when(leagueRepo.findLeagueIdByJoinCode("ABCD2345")).thenReturn(Optional.of(42L));
        when(leagueRepo.lockNumTeams(42L)).thenReturn(Optional.of(12));
        when(teamInfoRepo.isLeagueMember(JOINER_ID, 42L)).thenReturn(false);
        when(leagueRepo.countTeams(42L)).thenReturn(5);
        when(teamInfoRepo.createTeam(42L, JOINER_ID, "New Team")).thenReturn(Optional.of(
                new TeamInfoDto(TEAM_ID, JOINER_ID, 42L, BigDecimal.ZERO, 0, 0, "New Team", "joiner")));
        when(userRepo.findById(JOINER_ID)).thenReturn(Optional.of(
                new UserDto(JOINER_ID, "j@x.com", "J", "Oiner", "joiner", "hash", NOW, NOW)));

        TeamInfoDto team = service.joinByCode(JOINER_ID, " abcd2345 ", "  New Team  ");

        assertThat(team.teamName()).isEqualTo("New Team");
        verify(teamInfoRepo).createTeam(42L, JOINER_ID, "New Team");
        verify(eventRepo).record(eq(42L), eq(LeagueEventType.MEMBER_JOINED), eq(JOINER_ID),
                eq(JOINER_ID), eq(false), any());
    }

    @Test
    void joinByCode_unknownCode_404() {
        when(leagueRepo.findLeagueIdByJoinCode("BADCODE1")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.joinByCode(JOINER_ID, "badcode1", "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void joinByCode_draftStarted_409() {
        when(leagueRepo.findLeagueIdByJoinCode("ABCD2345")).thenReturn(Optional.of(42L));
        when(leagueRepo.lockNumTeams(42L)).thenReturn(Optional.of(12));
        when(draftRepo.isDraftStarted(42L)).thenReturn(true);

        assertThatThrownBy(() -> service.joinByCode(JOINER_ID, "ABCD2345", "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(teamInfoRepo, never()).createTeam(any(), any(), any());
    }

    @Test
    void joinByCode_alreadyMember_409() {
        when(leagueRepo.findLeagueIdByJoinCode("ABCD2345")).thenReturn(Optional.of(42L));
        when(leagueRepo.lockNumTeams(42L)).thenReturn(Optional.of(12));
        when(teamInfoRepo.isLeagueMember(JOINER_ID, 42L)).thenReturn(true);

        assertThatThrownBy(() -> service.joinByCode(JOINER_ID, "ABCD2345", "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(teamInfoRepo, never()).createTeam(any(), any(), any());
    }

    @Test
    void joinByCode_full_409() {
        when(leagueRepo.findLeagueIdByJoinCode("ABCD2345")).thenReturn(Optional.of(42L));
        when(leagueRepo.lockNumTeams(42L)).thenReturn(Optional.of(12));
        when(teamInfoRepo.isLeagueMember(JOINER_ID, 42L)).thenReturn(false);
        when(leagueRepo.countTeams(42L)).thenReturn(12);

        assertThatThrownBy(() -> service.joinByCode(JOINER_ID, "ABCD2345", "Team"))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(teamInfoRepo, never()).createTeam(any(), any(), any());
    }
}
