package com.example.StartOrBenchAPI.fantasy.draft;

import com.example.StartOrBenchAPI.fantasy.draft.dto.CreateDraftDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftOrderEntryDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftPickDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftStateDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.MakePickDto;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.season.DraftCompletedEvent;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DraftServiceTest {

    @Mock private DraftRepository draftRepo;
    @Mock private FantasyLeagueRepository leagueRepo;
    @Mock private LeagueEventRepository eventRepo;
    @Mock private SeasonRepository seasonRepo;
    @Mock private ApplicationEventPublisher events;

    private DraftService service;

    private static final Long LEAGUE = 7L;
    private static final Long DRAFT = 3L;
    private static final UUID COMMISSIONER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID CAROL = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID TEAM_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID TEAM_B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID TEAM_C = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000f1");
    private static final UUID DEF = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        service = new DraftService(draftRepo, leagueRepo, eventRepo, seasonRepo, events);
    }

    private FantasyLeagueDto league(String provider, int numTeams, int rosterSize) {
        return new FantasyLeagueDto(LEAGUE, null, provider, COMMISSIONER, 2026, "Test League", Visibility.PRIVATE,
                JoinPolicy.COMMISSIONER_INVITE, rosterSize, numTeams, null, null, null, NOW, NOW);
    }

    private DraftDto draft(DraftStatus status, DraftType type, int rounds) {
        return new DraftDto(DRAFT, LEAGUE, type, status, rounds, null, OffsetDateTime.now(), null, null);
    }

    private DraftPickDto onTheClock(int pickNo, UUID team) {
        return new DraftPickDto(pickNo, 1, pickNo, team, "Team", null, null, null, null, null, null);
    }

    private DraftPickDto made(int pickNo, UUID team) {
        return new DraftPickDto(pickNo, 1, pickNo, team, "Team", PLAYER, null, "Pat Mahomes", "QB", BOB, OffsetDateTime.now());
    }

    private void assertStatus(Throwable t, HttpStatus expected) {
        assertThat(t).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) t).getStatusCode()).isEqualTo(expected);
    }

    // ---- pick order maths ----

    @Test
    void buildPicks_snake_reversesEveryEvenRound() {
        List<PickSlot> picks = DraftService.buildPicks(DraftType.SNAKE, List.of(TEAM_A, TEAM_B, TEAM_C), 3);

        assertThat(picks.stream().map(PickSlot::teamId).toList()).containsExactly(
                TEAM_A, TEAM_B, TEAM_C,
                TEAM_C, TEAM_B, TEAM_A,
                TEAM_A, TEAM_B, TEAM_C);
        assertThat(picks.stream().map(PickSlot::pickNo).toList()).containsExactly(1, 2, 3, 4, 5, 6, 7, 8, 9);
        assertThat(picks.stream().map(PickSlot::round).toList()).containsExactly(1, 1, 1, 2, 2, 2, 3, 3, 3);
        assertThat(picks.stream().map(PickSlot::slot).toList()).containsExactly(1, 2, 3, 3, 2, 1, 1, 2, 3);
    }

    @Test
    void buildPicks_linear_repeatsTheSameOrder() {
        List<PickSlot> picks = DraftService.buildPicks(DraftType.LINEAR, List.of(TEAM_A, TEAM_B), 3);

        assertThat(picks.stream().map(PickSlot::teamId).toList())
                .containsExactly(TEAM_A, TEAM_B, TEAM_A, TEAM_B, TEAM_A, TEAM_B);
        assertThat(picks.stream().map(PickSlot::slot).toList()).containsExactly(1, 2, 1, 2, 1, 2);
    }

    @Test
    void buildPicks_giveEachTeamOnePickPerRound() {
        List<UUID> teams = List.of(TEAM_A, TEAM_B, TEAM_C);
        List<PickSlot> picks = DraftService.buildPicks(DraftType.SNAKE, teams, 15);

        assertThat(picks).hasSize(45);
        for (UUID team : teams) {
            assertThat(picks.stream().filter(p -> p.teamId().equals(team)).count()).isEqualTo(15);
        }
        assertThat(picks.stream().map(PickSlot::pickNo).collect(Collectors.toSet())).hasSize(45);
    }

    // ---- create / delete ----

    @Test
    void createDraft_usesRosterSizeAsRounds() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10, 15)));
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.empty(), Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(draftRepo.insertDraft(LEAGUE, DraftType.SNAKE, 15, null)).thenReturn(DRAFT);

        assertThat(service.createDraft(LEAGUE, new CreateDraftDto(DraftType.SNAKE, null)).rounds()).isEqualTo(15);
    }

    @Test
    void createDraft_noSuchLeague_404() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createDraft(LEAGUE, new CreateDraftDto(DraftType.SNAKE, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void createDraft_importedLeague_409() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("sleeper", 10, 15)));

        assertThatThrownBy(() -> service.createDraft(LEAGUE, new CreateDraftDto(DraftType.SNAKE, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(draftRepo, never()).insertDraft(any(), any(), anyInt(), any());
    }

    @Test
    void createDraft_alreadyExists_409() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10, 15)));
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));

        assertThatThrownBy(() -> service.createDraft(LEAGUE, new CreateDraftDto(DraftType.LINEAR, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void createDraft_racingDuplicate_409() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10, 15)));
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.empty());
        when(draftRepo.insertDraft(LEAGUE, DraftType.SNAKE, 15, null)).thenThrow(new DuplicateKeyException("league_id"));

        assertThatThrownBy(() -> service.createDraft(LEAGUE, new CreateDraftDto(DraftType.SNAKE, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void deleteDraft_notStarted_deletes() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));

        service.deleteDraft(LEAGUE);

        verify(draftRepo).deleteDraft(DRAFT);
    }

    @Test
    void deleteDraft_started_409() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.IN_PROGRESS, DraftType.SNAKE, 15)));

        assertThatThrownBy(() -> service.deleteDraft(LEAGUE)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(draftRepo, never()).deleteDraft(any());
    }

    @Test
    void deleteDraft_noDraft_404() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteDraft(LEAGUE)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    // ---- order ----

    @Test
    void setOrder_everyTeamOnce_replacesOrder() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(List.of(TEAM_A, TEAM_B, TEAM_C));
        List<DraftOrderEntryDto> saved = List.of(new DraftOrderEntryDto(1, TEAM_C, "C", "c"));
        when(draftRepo.findOrder(DRAFT)).thenReturn(saved);

        assertThat(service.setOrder(LEAGUE, List.of(TEAM_C, TEAM_A, TEAM_B))).isEqualTo(saved);

        verify(draftRepo).replaceOrder(DRAFT, List.of(TEAM_C, TEAM_A, TEAM_B));
    }

    @Test
    void setOrder_missingTeam_400() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(List.of(TEAM_A, TEAM_B, TEAM_C));

        assertThatThrownBy(() -> service.setOrder(LEAGUE, List.of(TEAM_A, TEAM_B)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        verify(draftRepo, never()).replaceOrder(any(), any());
    }

    @Test
    void setOrder_duplicateTeam_400() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(List.of(TEAM_A, TEAM_B));

        assertThatThrownBy(() -> service.setOrder(LEAGUE, List.of(TEAM_A, TEAM_A)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void setOrder_teamFromAnotherLeague_400() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(List.of(TEAM_A, TEAM_B));

        assertThatThrownBy(() -> service.setOrder(LEAGUE, List.of(TEAM_A, TEAM_C)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void setOrder_afterStart_409() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.IN_PROGRESS, DraftType.SNAKE, 15)));

        assertThatThrownBy(() -> service.setOrder(LEAGUE, List.of(TEAM_A)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void randomizeOrder_usesEveryTeamOnce() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(List.of(TEAM_A, TEAM_B, TEAM_C));

        service.randomizeOrder(LEAGUE);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<UUID>> order = ArgumentCaptor.forClass(List.class);
        verify(draftRepo).replaceOrder(eq(DRAFT), order.capture());
        assertThat(order.getValue()).containsExactlyInAnyOrder(TEAM_A, TEAM_B, TEAM_C);
    }

    // ---- start ----

    private void stubStartable(int rosterSize) {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 2, rosterSize)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(List.of(TEAM_A, TEAM_B));
        when(draftRepo.findOrder(DRAFT)).thenReturn(List.of(
                new DraftOrderEntryDto(1, TEAM_B, "B", "b"), new DraftOrderEntryDto(2, TEAM_A, "A", "a")));
    }

    @Test
    void startDraft_createsEveryPickFromOrderAndRecordsEvent() {
        stubStartable(3);
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.IN_PROGRESS, DraftType.SNAKE, 3)));

        service.startDraft(LEAGUE, COMMISSIONER);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<PickSlot>> picks = ArgumentCaptor.forClass(List.class);
        verify(draftRepo).insertPicks(eq(DRAFT), picks.capture());
        assertThat(picks.getValue().stream().map(PickSlot::teamId).toList())
                .containsExactly(TEAM_B, TEAM_A, TEAM_A, TEAM_B, TEAM_B, TEAM_A);
        verify(draftRepo).markStarted(DRAFT, 3);
        verify(seasonRepo).setStatus(LEAGUE, "DRAFTING");
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.DRAFT_STARTED), eq(COMMISSIONER), eq(null),
                eq(false), any());
    }

    @Test
    void startDraft_roundsComeFromCurrentRosterSizeNotCreationTime() {
        stubStartable(16);
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.IN_PROGRESS, DraftType.SNAKE, 16)));

        service.startDraft(LEAGUE, COMMISSIONER);

        verify(draftRepo).markStarted(DRAFT, 16);
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 3, 5, 11})
    void startDraft_oddOrTooSmallTeamCount_409AndNothingChanges(int numTeams) {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", numTeams, 15)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(java.util.Collections.nCopies(numTeams, TEAM_A));

        assertThatThrownBy(() -> service.startDraft(LEAGUE, COMMISSIONER))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));

        verify(draftRepo, never()).insertPicks(any(), any());
        verify(draftRepo, never()).markStarted(any(), anyInt());
        verify(seasonRepo, never()).setStatus(any(), any());
        verify(eventRepo, never()).record(any(), any(), any(), any(), anyBoolean(), any());
    }

    @Test
    void startDraft_leagueNotFull_409() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 12, 15)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(List.of(TEAM_A, TEAM_B));

        assertThatThrownBy(() -> service.startDraft(LEAGUE, COMMISSIONER))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(draftRepo, never()).insertPicks(any(), any());
    }

    @Test
    void startDraft_noOrderSet_409() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 2, 15)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(List.of(TEAM_A, TEAM_B));
        when(draftRepo.findOrder(DRAFT)).thenReturn(List.of());

        assertThatThrownBy(() -> service.startDraft(LEAGUE, COMMISSIONER))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(draftRepo, never()).insertPicks(any(), any());
    }

    @Test
    void startDraft_orderMissingALateJoiner_409() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 2, 15)));
        when(draftRepo.findTeamIds(LEAGUE)).thenReturn(List.of(TEAM_A, TEAM_B));
        when(draftRepo.findOrder(DRAFT)).thenReturn(List.of(
                new DraftOrderEntryDto(1, TEAM_A, "A", "a"), new DraftOrderEntryDto(2, TEAM_C, "C", "c")));

        assertThatThrownBy(() -> service.startDraft(LEAGUE, COMMISSIONER))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void startDraft_alreadyStarted_409() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.COMPLETED, DraftType.SNAKE, 15)));

        assertThatThrownBy(() -> service.startDraft(LEAGUE, COMMISSIONER))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    // ---- picks ----

    private void stubInProgress(UUID teamOnClock, UUID teamOwner) {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.IN_PROGRESS, DraftType.SNAKE, 15)));
        when(draftRepo.findCurrentPick(DRAFT)).thenReturn(Optional.of(onTheClock(4, teamOnClock)));
        when(draftRepo.findTeamOwner(teamOnClock)).thenReturn(Optional.ofNullable(teamOwner));
    }

    private void stubPickable() {
        when(draftRepo.playerIsDraftable(PLAYER)).thenReturn(true);
        when(draftRepo.isTaken(DRAFT, LEAGUE, PLAYER, null)).thenReturn(false);
        when(draftRepo.countRemaining(DRAFT)).thenReturn(10);
        when(draftRepo.findPicks(DRAFT, 3)).thenReturn(List.of(made(4, TEAM_A)));
    }

    @Test
    void makePick_teamOwner_picksAndPutsPlayerOnBenchRoster() {
        stubInProgress(TEAM_A, BOB);
        stubPickable();

        DraftPickDto result = service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, null));

        assertThat(result.playerId()).isEqualTo(PLAYER);
        verify(draftRepo).makePick(DRAFT, 4, PLAYER, null, BOB);
        verify(draftRepo).addToRoster(TEAM_A, PLAYER, null);
        verify(draftRepo, never()).markCompleted(any());
    }

    @Test
    void makePick_commissionerPicksForSomeoneElsesTeam() {
        stubInProgress(TEAM_A, BOB);
        stubPickable();
        when(leagueRepo.isCommissioner(LEAGUE, COMMISSIONER)).thenReturn(true);

        service.makePick(LEAGUE, COMMISSIONER, false, new MakePickDto(PLAYER, null));

        verify(draftRepo).makePick(DRAFT, 4, PLAYER, null, COMMISSIONER);
        verify(draftRepo).addToRoster(TEAM_A, PLAYER, null);
    }

    @Test
    void makePick_adminPicksForSomeoneElsesTeam() {
        stubInProgress(TEAM_A, BOB);
        stubPickable();

        service.makePick(LEAGUE, CAROL, true, new MakePickDto(PLAYER, null));

        verify(draftRepo).makePick(DRAFT, 4, PLAYER, null, CAROL);
    }

    @Test
    void makePick_notYourTurn_403() {
        stubInProgress(TEAM_A, BOB);
        when(leagueRepo.isCommissioner(LEAGUE, CAROL)).thenReturn(false);

        assertThatThrownBy(() -> service.makePick(LEAGUE, CAROL, false, new MakePickDto(PLAYER, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
        verify(draftRepo, never()).makePick(any(), anyInt(), any(), any(), any());
    }

    @Test
    void makePick_teamWithNoLinkedUser_onlyCommissionerOrAdminMayPick() {
        stubInProgress(TEAM_A, null);
        when(leagueRepo.isCommissioner(LEAGUE, BOB)).thenReturn(false);

        assertThatThrownBy(() -> service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
    }

    @Test
    void makePick_draftNotInProgress_409() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));

        assertThatThrownBy(() -> service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void makePick_noDraft_404() {
        when(draftRepo.lockByLeague(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void makePick_bothOrNeitherAsset_400() {
        stubInProgress(TEAM_A, BOB);

        assertThatThrownBy(() -> service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, DEF)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> service.makePick(LEAGUE, BOB, false, new MakePickDto(null, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void makePick_playerNotDraftable_400() {
        stubInProgress(TEAM_A, BOB);
        when(draftRepo.playerIsDraftable(PLAYER)).thenReturn(false);

        assertThatThrownBy(() -> service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        verify(draftRepo, never()).makePick(any(), anyInt(), any(), any(), any());
    }

    @Test
    void makePick_unknownDefense_404() {
        stubInProgress(TEAM_A, BOB);
        when(draftRepo.defenseExists(DEF)).thenReturn(false);

        assertThatThrownBy(() -> service.makePick(LEAGUE, BOB, false, new MakePickDto(null, DEF)))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void makePick_defense_goesToRosterAsDefense() {
        stubInProgress(TEAM_A, BOB);
        when(draftRepo.defenseExists(DEF)).thenReturn(true);
        when(draftRepo.isTaken(DRAFT, LEAGUE, null, DEF)).thenReturn(false);
        when(draftRepo.countRemaining(DRAFT)).thenReturn(10);
        when(draftRepo.findPicks(DRAFT, 3)).thenReturn(List.of(made(4, TEAM_A)));

        service.makePick(LEAGUE, BOB, false, new MakePickDto(null, DEF));

        verify(draftRepo).makePick(DRAFT, 4, null, DEF, BOB);
        verify(draftRepo).addToRoster(TEAM_A, null, DEF);
    }

    @Test
    void makePick_alreadyTaken_409() {
        stubInProgress(TEAM_A, BOB);
        when(draftRepo.playerIsDraftable(PLAYER)).thenReturn(true);
        when(draftRepo.isTaken(DRAFT, LEAGUE, PLAYER, null)).thenReturn(true);

        assertThatThrownBy(() -> service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(draftRepo, never()).addToRoster(any(), any(), any());
    }

    @Test
    void makePick_uniqueConstraintRace_409() {
        stubInProgress(TEAM_A, BOB);
        when(draftRepo.playerIsDraftable(PLAYER)).thenReturn(true);
        when(draftRepo.isTaken(DRAFT, LEAGUE, PLAYER, null)).thenReturn(false);
        org.mockito.Mockito.doThrow(new DuplicateKeyException("uq_draft_player"))
                .when(draftRepo).makePick(DRAFT, 4, PLAYER, null, BOB);

        assertThatThrownBy(() -> service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(draftRepo, never()).addToRoster(any(), any(), any());
    }

    @Test
    void makePick_lastPick_completesDraftAndRecordsEvent() {
        stubInProgress(TEAM_A, BOB);
        when(draftRepo.playerIsDraftable(PLAYER)).thenReturn(true);
        when(draftRepo.isTaken(DRAFT, LEAGUE, PLAYER, null)).thenReturn(false);
        when(draftRepo.countRemaining(DRAFT)).thenReturn(0);
        when(draftRepo.findPicks(DRAFT, 3)).thenReturn(List.of(made(4, TEAM_A)));

        service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, null));

        verify(draftRepo).markCompleted(DRAFT);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.DRAFT_COMPLETED), eq(BOB), eq(null), eq(false), any());
        verify(seasonRepo).setStatus(LEAGUE, "DRAFT_COMPLETE");
        verify(events).publishEvent(new DraftCompletedEvent(LEAGUE));
    }

    @Test
    void makePick_notLastPick_doesNotRecordCompletion() {
        stubInProgress(TEAM_A, BOB);
        stubPickable();

        service.makePick(LEAGUE, BOB, false, new MakePickDto(PLAYER, null));

        verify(eventRepo, never()).record(any(), any(), any(), any(), anyBoolean(), any());
        verify(seasonRepo, never()).setStatus(any(), any());
        verify(events, never()).publishEvent(any(Object.class));
    }

    // ---- state / available ----

    @Test
    void getState_inProgress_includesPickOnTheClock() {
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.IN_PROGRESS, DraftType.SNAKE, 15)));
        when(draftRepo.findCurrentPick(DRAFT)).thenReturn(Optional.of(onTheClock(5, TEAM_B)));
        when(draftRepo.findPicks(DRAFT, 2)).thenReturn(List.of(made(3, TEAM_A), made(4, TEAM_B)));

        DraftStateDto state = service.getState(LEAGUE, 2);

        assertThat(state.currentPick().pickNo()).isEqualTo(5);
        assertThat(state.picks()).hasSize(2);
    }

    @Test
    void getState_notStartedOrCompleted_hasNoPickOnTheClock() {
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.COMPLETED, DraftType.SNAKE, 15)));

        assertThat(service.getState(LEAGUE, 0).currentPick()).isNull();
        verify(draftRepo, never()).findCurrentPick(any());
    }

    @Test
    void getState_negativeAfterPick_treatedAsZero() {
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.NOT_STARTED, DraftType.SNAKE, 15)));

        service.getState(LEAGUE, -5);

        verify(draftRepo).findPicks(DRAFT, 0);
    }

    @Test
    void getState_noDraft_404() {
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getState(LEAGUE, 0)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void available_ranksByPreviousSeasonAndUppercasesPosition() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10, 15)));
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.of(draft(DraftStatus.IN_PROGRESS, DraftType.SNAKE, 15)));
        when(draftRepo.findAvailable(2025, "QB", DRAFT, LEAGUE, 0, 25)).thenReturn(List.of());

        assertThat(service.available(LEAGUE, " qb ", 0, 25)).isEmpty();

        verify(draftRepo).findAvailable(2025, "QB", DRAFT, LEAGUE, 0, 25);
    }

    @Test
    void available_beforeDraftExists_stillWorksForBrowsing() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10, 15)));
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.empty());
        when(draftRepo.findAvailable(2025, null, -1L, LEAGUE, 0, 25)).thenReturn(List.of());

        assertThat(service.available(LEAGUE, null, 0, 25)).isEmpty();
    }

    @Test
    void available_unknownPosition_400() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10, 15)));

        assertThatThrownBy(() -> service.available(LEAGUE, "OL", 0, 25))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void available_badPaging_400() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 10, 15)));
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.empty());
        when(draftRepo.findAvailable(2025, null, -1L, LEAGUE, -1, 25)).thenThrow(new IllegalArgumentException("Page must be >= 0"));

        assertThatThrownBy(() -> service.available(LEAGUE, null, -1, 25))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void available_noSuchLeague_404() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.available(LEAGUE, null, 0, 25))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    private static int anyInt() {
        return org.mockito.ArgumentMatchers.anyInt();
    }
}
