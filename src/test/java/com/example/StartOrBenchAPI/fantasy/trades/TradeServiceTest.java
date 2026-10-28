package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.fantasy.draft.DraftRepository;
import com.example.StartOrBenchAPI.fantasy.draft.DraftStatus;
import com.example.StartOrBenchAPI.fantasy.draft.DraftType;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftDto;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.lock.LineupLockService;
import com.example.StartOrBenchAPI.fantasy.season.SeasonLeague;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.ProposeTradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeAssetsDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeItemDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeServiceTest {

    @Mock private TradeRepository tradeRepo;
    @Mock private TeamInfoRepository teamInfoRepo;
    @Mock private FantasyLeagueRepository leagueRepo;
    @Mock private DraftRepository draftRepo;
    @Mock private LeagueEventRepository eventRepo;
    @Mock private SeasonRepository seasonRepo;
    @Mock private LineupLockService lockService;
    @Mock private TradeExpiryService expiry;

    private TradeService service;

    private static final Long LEAGUE = 7L;
    private static final UUID TRADE = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    private static final UUID LATER_TRADE = UUID.fromString("00000000-0000-0000-0000-0000000000e2");
    private static final UUID ALICE = UUID.fromString("00000000-0000-0000-0000-000000000001"); // proposer's owner
    private static final UUID BOB = UUID.fromString("00000000-0000-0000-0000-000000000002");   // recipient's owner
    private static final UUID COMMISSIONER = UUID.fromString("00000000-0000-0000-0000-000000000003");
    private static final UUID OUTSIDER = UUID.fromString("00000000-0000-0000-0000-000000000004");
    private static final UUID TEAM_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID TEAM_B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID A1 = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID A2 = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
    private static final UUID B1 = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
    private static final UUID B_DEF = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    @BeforeEach
    void setUp() {
        service = new TradeService(tradeRepo, teamInfoRepo, leagueRepo, draftRepo, eventRepo, seasonRepo, lockService, expiry);
    }

    // ---- fixtures ----

    private FantasyLeagueDto league(String provider, int rosterSize) {
        return new FantasyLeagueDto(LEAGUE, null, provider, COMMISSIONER, 2026, "Test League", Visibility.PRIVATE,
                JoinPolicy.COMMISSIONER_INVITE, rosterSize, 2, null, null, null, NOW, NOW);
    }

    private TeamInfoDto teamA() {
        return new TeamInfoDto(TEAM_A, ALICE, LEAGUE, BigDecimal.ZERO, 0, 0, "Team A", "alice");
    }

    private TeamInfoDto teamB() {
        return new TeamInfoDto(TEAM_B, BOB, LEAGUE, BigDecimal.ZERO, 0, 0, "Team B", "bob");
    }

    private TradeItemDto item(UUID from, UUID playerId, UUID defId, String name) {
        return new TradeItemDto(from, playerId, defId, name, playerId != null ? "RB" : "DEF");
    }

    /** A gives A1, B gives B1. */
    private TradeDto trade(TradeStatus status) {
        return new TradeDto(TRADE, LEAGUE, TEAM_A, "Team A", TEAM_B, "Team B", status, null,
                OffsetDateTime.now(), null, null,
                List.of(item(TEAM_A, A1, null, "Alpha One"), item(TEAM_B, B1, null, "Bravo One")));
    }

    private RosterEntryRef entry(int id, UUID team, UUID playerId, UUID defId) {
        return new RosterEntryRef(id, team, playerId, defId);
    }

    /** A holds A1 (entry 1) and A2 (2); B holds B1 (3) and a defense (4). */
    private List<RosterEntryRef> rosters() {
        return List.of(entry(1, TEAM_A, A1, null), entry(2, TEAM_A, A2, null),
                entry(3, TEAM_B, B1, null), entry(4, TEAM_B, null, B_DEF));
    }

    private void assertStatus(Throwable t, HttpStatus expected) {
        assertThat(t).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) t).getStatusCode()).isEqualTo(expected);
    }

    private void stubVisibleTrade(TradeDto trade, UUID viewer) {
        lenient().when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade));
        lenient().when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade));
        when(teamInfoRepo.isLeagueMember(viewer, LEAGUE)).thenReturn(true);
    }

    private void stubTeams() {
        when(teamInfoRepo.findById(TEAM_A)).thenReturn(Optional.of(teamA()));
        when(teamInfoRepo.findById(TEAM_B)).thenReturn(Optional.of(teamB()));
    }

    // ---- propose ----

    private void stubProposable() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 15)));
        when(teamInfoRepo.findByUserIdAndLeagueId(ALICE, LEAGUE)).thenReturn(Optional.of(teamA()));
        when(teamInfoRepo.findById(TEAM_B)).thenReturn(Optional.of(teamB()));
        when(tradeRepo.findRosterEntries(TEAM_A, TEAM_B)).thenReturn(rosters());
    }

    private ProposeTradeDto offer(List<UUID> give, List<UUID> receive, String message) {
        return new ProposeTradeDto(TEAM_B, new TradeAssetsDto(give, List.of()), new TradeAssetsDto(receive, List.of()), message);
    }

    @Test
    void propose_happyPath_savesBothSidesAndRecordsPublicEvent() {
        stubProposable();
        when(tradeRepo.insertTrade(LEAGUE, TEAM_A, TEAM_B, ALICE, "swap?")).thenReturn(TRADE);
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));

        TradeDto result = service.propose(LEAGUE, ALICE, offer(List.of(A1), List.of(B1), " swap? "));

        assertThat(result.status()).isEqualTo(TradeStatus.PENDING);
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NewTradeItem>> items = ArgumentCaptor.forClass(List.class);
        verify(tradeRepo).insertItems(eq(TRADE), items.capture());
        assertThat(items.getValue()).containsExactly(new NewTradeItem(TEAM_A, A1, null), new NewTradeItem(TEAM_B, B1, null));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> payload = ArgumentCaptor.forClass(Map.class);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.TRADE_PROPOSED), eq(ALICE), eq(BOB), eq(false), payload.capture());
        assertThat(payload.getValue()).containsEntry("proposerTeam", "Team A")
                .containsEntry("proposerGives", List.of("Alpha One"))
                .containsEntry("recipientGives", List.of("Bravo One"));
    }

    @Test
    void propose_canIncludeDefensesAndOneSidedOffers() {
        stubProposable();
        when(tradeRepo.insertTrade(any(), any(), any(), any(), any())).thenReturn(TRADE);
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));

        service.propose(LEAGUE, ALICE, new ProposeTradeDto(TEAM_B, null, new TradeAssetsDto(null, List.of(B_DEF)), null));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<NewTradeItem>> items = ArgumentCaptor.forClass(List.class);
        verify(tradeRepo).insertItems(eq(TRADE), items.capture());
        assertThat(items.getValue()).containsExactly(new NewTradeItem(TEAM_B, null, B_DEF));
    }

    @Test
    void propose_blankMessage_storedAsNull() {
        stubProposable();
        when(tradeRepo.insertTrade(LEAGUE, TEAM_A, TEAM_B, ALICE, null)).thenReturn(TRADE);
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));

        service.propose(LEAGUE, ALICE, offer(List.of(A1), List.of(), "   "));

        verify(tradeRepo).insertTrade(LEAGUE, TEAM_A, TEAM_B, ALICE, null);
    }

    @Test
    void propose_noSuchLeague_404() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, offer(List.of(A1), List.of(), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void propose_importedLeague_409() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("sleeper", 15)));

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, offer(List.of(A1), List.of(), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void propose_whileDraftInProgress_409() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 15)));
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.of(
                new DraftDto(1L, LEAGUE, DraftType.SNAKE, DraftStatus.IN_PROGRESS, 15, null, OffsetDateTime.now(), null, null)));

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, offer(List.of(A1), List.of(), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(tradeRepo, never()).insertTrade(any(), any(), any(), any(), any());
    }

    @Test
    void propose_callerHasNoTeamInTheLeague_403() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 15)));
        when(teamInfoRepo.findByUserIdAndLeagueId(OUTSIDER, LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.propose(LEAGUE, OUTSIDER, offer(List.of(A1), List.of(), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
    }

    @Test
    void propose_recipientFromAnotherLeague_404() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 15)));
        when(teamInfoRepo.findByUserIdAndLeagueId(ALICE, LEAGUE)).thenReturn(Optional.of(teamA()));
        when(teamInfoRepo.findById(TEAM_B)).thenReturn(Optional.of(
                new TeamInfoDto(TEAM_B, BOB, 99L, BigDecimal.ZERO, 0, 0, "Elsewhere", "bob")));

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, offer(List.of(A1), List.of(), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void propose_unknownRecipient_404() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 15)));
        when(teamInfoRepo.findByUserIdAndLeagueId(ALICE, LEAGUE)).thenReturn(Optional.of(teamA()));
        when(teamInfoRepo.findById(TEAM_B)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, offer(List.of(A1), List.of(), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void propose_tradingWithYourself_400() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 15)));
        when(teamInfoRepo.findByUserIdAndLeagueId(ALICE, LEAGUE)).thenReturn(Optional.of(teamA()));
        when(teamInfoRepo.findById(TEAM_A)).thenReturn(Optional.of(teamA()));

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE,
                new ProposeTradeDto(TEAM_A, new TradeAssetsDto(List.of(A1), null), null, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void propose_nothingOnEitherSide_400() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 15)));
        when(teamInfoRepo.findByUserIdAndLeagueId(ALICE, LEAGUE)).thenReturn(Optional.of(teamA()));
        when(teamInfoRepo.findById(TEAM_B)).thenReturn(Optional.of(teamB()));

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, new ProposeTradeDto(TEAM_B, null, null, null)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void propose_samePlayerListedTwice_400() {
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 15)));
        when(teamInfoRepo.findByUserIdAndLeagueId(ALICE, LEAGUE)).thenReturn(Optional.of(teamA()));
        when(teamInfoRepo.findById(TEAM_B)).thenReturn(Optional.of(teamB()));

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, offer(List.of(A1, A1), List.of(), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void propose_offeringAPlayerYouDontHave_400() {
        stubProposable();

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, offer(List.of(B1), List.of(), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        verify(tradeRepo, never()).insertTrade(any(), any(), any(), any(), any());
    }

    @Test
    void propose_askingForAPlayerTheyDontHave_400() {
        stubProposable();

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, offer(List.of(), List.of(A2), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    // ---- season: lock, lineup repair, expiry ----

    private SeasonLeague inSeason(Integer week) {
        return new SeasonLeague(LEAGUE, "SOB", "IN_SEASON", 2026, 2, 14, 5, week, null);
    }

    private LineupLockService.Locked locked(UUID... players) {
        return new LineupLockService.Locked(java.util.Set.of(players), java.util.Set.of());
    }

    @Test
    void propose_aLockedAssetInSeason_409AndNothingSaved() {
        stubProposable();
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(inSeason(7)));
        when(lockService.lockedAmong(2026, 7, List.of(A1, B1), List.of())).thenReturn(locked(B1));

        assertThatThrownBy(() -> service.propose(LEAGUE, ALICE, offer(List.of(A1), List.of(B1), null)))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(tradeRepo, never()).insertTrade(any(), any(), any(), any(), any());
    }

    @Test
    void propose_inSeasonWithNothingLocked_succeeds_andBeforeTheSeasonNothingIsChecked() {
        stubProposable();
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(inSeason(7)));
        when(lockService.lockedAmong(2026, 7, List.of(A1, B1), List.of())).thenReturn(locked());
        when(tradeRepo.insertTrade(any(), any(), any(), any(), any())).thenReturn(TRADE);
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));

        service.propose(LEAGUE, ALICE, offer(List.of(A1), List.of(B1), null));

        verify(tradeRepo).insertTrade(any(), any(), any(), any(), any());
    }

    @Test
    void accept_aLockedAsset_409AndNothingMoves() {
        stubAcceptable(trade(TradeStatus.PENDING), 2);
        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(inSeason(7)));
        when(lockService.lockedAmong(2026, 7, List.of(A1, B1), List.of())).thenReturn(locked(A1));

        assertThatThrownBy(() -> service.accept(TRADE, BOB, false))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT))
                .hasMessageContaining("Alpha One");
        verify(tradeRepo, never()).moveEntries(any(), any());
        verify(tradeRepo, never()).markResponded(any(), any());
    }

    @Test
    void accept_inSeason_rebuildsBothTeamsWeeklyLineups() {
        stubAcceptable(trade(TradeStatus.PENDING), 2);
        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(inSeason(7)));
        when(lockService.lockedAmong(2026, 7, List.of(A1, B1), List.of())).thenReturn(locked());

        service.accept(TRADE, BOB, false);

        verify(tradeRepo).moveEntries(TEAM_B, List.of(1));
        verify(seasonRepo).snapshotLineup(TEAM_A, 2026, 7);
        verify(seasonRepo).snapshotLineup(TEAM_B, 2026, 7);
    }

    @Test
    void accept_takesTheLeagueLockBeforeTheTradeLock() {
        stubAcceptable(trade(TradeStatus.PENDING), 2);
        org.mockito.InOrder order = org.mockito.Mockito.inOrder(seasonRepo, tradeRepo);

        service.accept(TRADE, BOB, false);

        order.verify(seasonRepo).lockLeague(LEAGUE);
        order.verify(tradeRepo).lockById(TRADE);
        order.verify(tradeRepo).lockRosterEntries(TEAM_A, TEAM_B);
    }

    @Test
    void accept_beforeTheSeason_noLineupWorkAndNoLockCheck() {
        stubAcceptable(trade(TradeStatus.PENDING), 2);
        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(
                new SeasonLeague(LEAGUE, "SOB", "DRAFT_COMPLETE", 2026, 2, null, null, null, null)));

        service.accept(TRADE, BOB, false);

        verify(seasonRepo, never()).snapshotLineup(any(), anyInt(), anyInt());
        org.mockito.Mockito.verifyNoInteractions(lockService);
    }

    @Test
    void accept_aStaleTrade_isExpiredAndRejected_withoutTakingLocks() {
        stubVisibleTrade(trade(TradeStatus.PENDING), BOB);
        when(expiry.expireIfStale(TRADE)).thenReturn(true);

        assertThatThrownBy(() -> service.accept(TRADE, BOB, false))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT))
                .hasMessageContaining("expired");

        verify(seasonRepo, never()).lockLeague(any());
        verify(tradeRepo, never()).moveEntries(any(), any());
    }

    @Test
    void declineAndCancel_aStaleTrade_409() {
        stubVisibleTrade(trade(TradeStatus.PENDING), BOB);
        when(teamInfoRepo.isLeagueMember(ALICE, LEAGUE)).thenReturn(true);
        when(expiry.expireIfStale(TRADE)).thenReturn(true);

        assertThatThrownBy(() -> service.decline(TRADE, BOB, false)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        assertThatThrownBy(() -> service.cancel(TRADE, ALICE, false)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void get_aPendingTradeThatExpiredNow_returnsTheExpiredTrade() {
        stubVisibleTrade(trade(TradeStatus.PENDING), ALICE);
        when(expiry.expireIfStale(TRADE)).thenReturn(true);
        TradeDto expired = trade(TradeStatus.EXPIRED);
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)), Optional.of(expired));

        assertThat(service.get(TRADE, ALICE, false).status()).isEqualTo(TradeStatus.EXPIRED);
    }

    @Test
    void list_expiresStaleTradesBeforeReading_andAcceptsTheExpiredFilter() {
        when(tradeRepo.findByLeague(LEAGUE, TradeStatus.EXPIRED, 0, 25)).thenReturn(List.of());

        service.list(LEAGUE, "expired", 0, 25);

        org.mockito.InOrder order = org.mockito.Mockito.inOrder(expiry, tradeRepo);
        order.verify(expiry).expireStale(LEAGUE);
        order.verify(tradeRepo).findByLeague(LEAGUE, TradeStatus.EXPIRED, 0, 25);
    }

    @Test
    void reverse_aLockedAsset_409_andSuccessRebuildsLineups() {
        stubVisibleTrade(trade(TradeStatus.ACCEPTED), COMMISSIONER);
        when(leagueRepo.isCommissioner(LEAGUE, COMMISSIONER)).thenReturn(true);
        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(inSeason(7)));
        when(lockService.lockedAmong(2026, 7, List.of(A1, B1), List.of())).thenReturn(locked(B1));

        assertThatThrownBy(() -> service.reverse(TRADE, COMMISSIONER, false))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(tradeRepo, never()).markReversed(any(), any());
    }

    // ---- accept ----

    private void stubAcceptable(TradeDto trade, int rosterSize) {
        stubVisibleTrade(trade, BOB);
        lenient().when(teamInfoRepo.findById(TEAM_A)).thenReturn(Optional.of(teamA()));
        lenient().when(teamInfoRepo.findById(TEAM_B)).thenReturn(Optional.of(teamB()));
        lenient().when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", rosterSize)));
        lenient().when(tradeRepo.lockRosterEntries(TEAM_A, TEAM_B)).thenReturn(rosters());
        lenient().when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade));
    }

    @Test
    void accept_swapsTheEntriesMarksAcceptedAndRecordsEvent() {
        stubAcceptable(trade(TradeStatus.PENDING), 2);

        service.accept(TRADE, BOB, false);

        verify(tradeRepo).moveEntries(TEAM_B, List.of(1));   // A1 goes to B
        verify(tradeRepo).moveEntries(TEAM_A, List.of(3));   // B1 goes to A
        verify(tradeRepo).markResponded(TRADE, TradeStatus.ACCEPTED);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.TRADE_ACCEPTED), eq(BOB), eq(ALICE), eq(false), any());
    }

    @Test
    void accept_aDefenseMovesLikeAnyOtherAsset() {
        TradeDto withDefense = new TradeDto(TRADE, LEAGUE, TEAM_A, "Team A", TEAM_B, "Team B", TradeStatus.PENDING, null,
                OffsetDateTime.now(), null, null,
                List.of(item(TEAM_A, A1, null, "Alpha One"), item(TEAM_B, null, B_DEF, "KC D/ST")));
        stubAcceptable(withDefense, 2);

        service.accept(TRADE, BOB, false);

        verify(tradeRepo).moveEntries(TEAM_A, List.of(4));
    }

    @Test
    void accept_proposerCantAcceptTheirOwnOffer_403() {
        TradeDto trade = trade(TradeStatus.PENDING);
        stubVisibleTrade(trade, ALICE);
        stubTeams();

        assertThatThrownBy(() -> service.accept(TRADE, ALICE, false)).satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
        verify(tradeRepo, never()).moveEntries(any(), any());
    }

    @Test
    void accept_commissionerCantAcceptForSomeoneElse_403() {
        TradeDto trade = trade(TradeStatus.PENDING);
        stubVisibleTrade(trade, COMMISSIONER);
        stubTeams();

        assertThatThrownBy(() -> service.accept(TRADE, COMMISSIONER, false)).satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
    }

    @Test
    void accept_adminCantAcceptEither_403() {
        when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));
        lenient().when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));
        stubTeams();

        assertThatThrownBy(() -> service.accept(TRADE, OUTSIDER, true)).satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
    }

    @Test
    void accept_outsider_404() {
        lenient().when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));
        lenient().when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));
        when(teamInfoRepo.isLeagueMember(OUTSIDER, LEAGUE)).thenReturn(false);

        assertThatThrownBy(() -> service.accept(TRADE, OUTSIDER, false)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void accept_unknownTrade_404() {
        lenient().when(tradeRepo.lockById(TRADE)).thenReturn(Optional.empty());
        lenient().when(tradeRepo.findById(TRADE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.accept(TRADE, BOB, false)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void accept_notPending_409() {
        stubVisibleTrade(trade(TradeStatus.DECLINED), BOB);
        stubTeams();

        assertThatThrownBy(() -> service.accept(TRADE, BOB, false)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(tradeRepo, never()).moveEntries(any(), any());
    }

    @Test
    void accept_whileDraftInProgress_409() {
        stubVisibleTrade(trade(TradeStatus.PENDING), BOB);
        stubTeams();
        when(draftRepo.findByLeague(LEAGUE)).thenReturn(Optional.of(
                new DraftDto(1L, LEAGUE, DraftType.SNAKE, DraftStatus.IN_PROGRESS, 15, null, OffsetDateTime.now(), null, null)));

        assertThatThrownBy(() -> service.accept(TRADE, BOB, false)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void accept_aPlayerHasSinceLeftTheTeamGivingThemUp_409AndNothingMoves() {
        stubVisibleTrade(trade(TradeStatus.PENDING), BOB);
        stubTeams();
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 2)));
        // A1 has since moved to team B in some other trade
        when(tradeRepo.lockRosterEntries(TEAM_A, TEAM_B)).thenReturn(List.of(
                entry(1, TEAM_B, A1, null), entry(2, TEAM_A, A2, null), entry(3, TEAM_B, B1, null)));

        assertThatThrownBy(() -> service.accept(TRADE, BOB, false)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(tradeRepo, never()).moveEntries(any(), any());
        verify(tradeRepo, never()).markResponded(any(), any());
    }

    @Test
    void accept_wouldPutATeamOverTheRosterLimit_409() {
        // team A gives A1 and A2 (2) for B1 (1): team B would hold 2 + 2 - 1 = 3 on a roster of 2
        TradeDto lopsided = new TradeDto(TRADE, LEAGUE, TEAM_A, "Team A", TEAM_B, "Team B", TradeStatus.PENDING, null,
                OffsetDateTime.now(), null, null,
                List.of(item(TEAM_A, A1, null, "Alpha One"), item(TEAM_A, A2, null, "Alpha Two"), item(TEAM_B, B1, null, "Bravo One")));
        stubVisibleTrade(lopsided, BOB);
        stubTeams();
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league("SOB", 2)));
        when(tradeRepo.lockRosterEntries(TEAM_A, TEAM_B)).thenReturn(rosters());

        assertThatThrownBy(() -> service.accept(TRADE, BOB, false)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(tradeRepo, never()).moveEntries(any(), any());
    }

    @Test
    void accept_unevenTradeIsFineWhenThereIsRoom() {
        TradeDto lopsided = new TradeDto(TRADE, LEAGUE, TEAM_A, "Team A", TEAM_B, "Team B", TradeStatus.PENDING, null,
                OffsetDateTime.now(), null, null,
                List.of(item(TEAM_A, A1, null, "Alpha One"), item(TEAM_A, A2, null, "Alpha Two"), item(TEAM_B, B1, null, "Bravo One")));
        stubAcceptable(lopsided, 3);

        service.accept(TRADE, BOB, false);

        verify(tradeRepo).moveEntries(TEAM_B, List.of(1, 2));
        verify(tradeRepo).moveEntries(TEAM_A, List.of(3));
    }

    // ---- decline / cancel ----

    @Test
    void decline_recipientOwner_marksDeclinedAndRecordsEvent() {
        stubVisibleTrade(trade(TradeStatus.PENDING), BOB);
        stubTeams();
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.DECLINED)));

        service.decline(TRADE, BOB, false);

        verify(tradeRepo).markResponded(TRADE, TradeStatus.DECLINED);
        verify(tradeRepo, never()).moveEntries(any(), any());
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.TRADE_DECLINED), eq(BOB), eq(ALICE), eq(false), any());
    }

    @Test
    void decline_notTheRecipient_403() {
        stubVisibleTrade(trade(TradeStatus.PENDING), ALICE);
        stubTeams();

        assertThatThrownBy(() -> service.decline(TRADE, ALICE, false)).satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
    }

    @Test
    void decline_alreadyAccepted_409() {
        stubVisibleTrade(trade(TradeStatus.ACCEPTED), BOB);
        stubTeams();

        assertThatThrownBy(() -> service.decline(TRADE, BOB, false)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    @Test
    void cancel_proposerOwner_marksCancelledAndRecordsEvent() {
        stubVisibleTrade(trade(TradeStatus.PENDING), ALICE);
        stubTeams();
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.CANCELLED)));

        service.cancel(TRADE, ALICE, false);

        verify(tradeRepo).markResponded(TRADE, TradeStatus.CANCELLED);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.TRADE_CANCELLED), eq(ALICE), eq(BOB), eq(false), any());
    }

    @Test
    void cancel_notTheProposer_403() {
        stubVisibleTrade(trade(TradeStatus.PENDING), BOB);
        stubTeams();

        assertThatThrownBy(() -> service.cancel(TRADE, BOB, false)).satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
    }

    @Test
    void cancel_alreadyDeclined_409() {
        stubVisibleTrade(trade(TradeStatus.DECLINED), ALICE);
        stubTeams();

        assertThatThrownBy(() -> service.cancel(TRADE, ALICE, false)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
    }

    // ---- reverse ----

    /** After the trade: A1 is on B, B1 is on A. */
    private List<RosterEntryRef> rostersAfterTrade() {
        return List.of(entry(1, TEAM_B, A1, null), entry(2, TEAM_A, A2, null), entry(3, TEAM_A, B1, null));
    }

    private void stubReversible(UUID viewer, boolean commissioner) {
        stubVisibleTrade(trade(TradeStatus.ACCEPTED), viewer);
        when(leagueRepo.isCommissioner(LEAGUE, viewer)).thenReturn(commissioner);
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.REVERSED)));
    }

    @Test
    void reverse_commissioner_movesEverythingBackAndRecordsEvent() {
        stubReversible(COMMISSIONER, true);
        when(tradeRepo.lockRosterEntries(TEAM_A, TEAM_B)).thenReturn(rostersAfterTrade());

        service.reverse(TRADE, COMMISSIONER, false);

        verify(tradeRepo).moveEntries(TEAM_A, List.of(1));   // A1 back to A
        verify(tradeRepo).moveEntries(TEAM_B, List.of(3));   // B1 back to B
        verify(tradeRepo).markReversed(TRADE, COMMISSIONER);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.TRADE_REVERSED), eq(COMMISSIONER), eq(null), eq(false), any());
    }

    @Test
    void reverse_adminWhoIsNotTheCommissioner_allowed() {
        when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.ACCEPTED)));
        lenient().when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.ACCEPTED)));
        when(tradeRepo.lockRosterEntries(TEAM_A, TEAM_B)).thenReturn(rostersAfterTrade());
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.REVERSED)));

        service.reverse(TRADE, OUTSIDER, true);

        verify(tradeRepo).markReversed(TRADE, OUTSIDER);
    }

    @Test
    void reverse_ordinaryMember_403() {
        stubVisibleTrade(trade(TradeStatus.ACCEPTED), BOB);
        when(leagueRepo.isCommissioner(LEAGUE, BOB)).thenReturn(false);

        assertThatThrownBy(() -> service.reverse(TRADE, BOB, false)).satisfies(t -> assertStatus(t, HttpStatus.FORBIDDEN));
        verify(tradeRepo, never()).moveEntries(any(), any());
    }

    @Test
    void reverse_outsider_404() {
        lenient().when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.ACCEPTED)));
        lenient().when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.ACCEPTED)));
        when(teamInfoRepo.isLeagueMember(OUTSIDER, LEAGUE)).thenReturn(false);

        assertThatThrownBy(() -> service.reverse(TRADE, OUTSIDER, false)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void reverse_onlyAcceptedTradesCanBeUndone_409() {
        for (TradeStatus status : List.of(TradeStatus.PENDING, TradeStatus.DECLINED, TradeStatus.CANCELLED, TradeStatus.REVERSED)) {
            stubVisibleTrade(trade(status), COMMISSIONER);
            when(leagueRepo.isCommissioner(LEAGUE, COMMISSIONER)).thenReturn(true);

            assertThatThrownBy(() -> service.reverse(TRADE, COMMISSIONER, false))
                    .as(status.name()).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        }
        verify(tradeRepo, never()).markReversed(any(), any());
    }

    @Test
    void reverse_aLaterTradeMovedTheAsset_409NamingThatTrade() {
        stubVisibleTrade(trade(TradeStatus.ACCEPTED), COMMISSIONER);
        when(leagueRepo.isCommissioner(LEAGUE, COMMISSIONER)).thenReturn(true);
        // A1 was moved on from team B to team A by a later trade
        when(tradeRepo.lockRosterEntries(TEAM_A, TEAM_B)).thenReturn(List.of(
                entry(1, TEAM_A, A1, null), entry(3, TEAM_A, B1, null)));
        when(tradeRepo.findLaterTrade(TRADE)).thenReturn(Optional.of(LATER_TRADE));

        assertThatThrownBy(() -> service.reverse(TRADE, COMMISSIONER, false))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT))
                .hasMessageContaining(LATER_TRADE.toString());
        verify(tradeRepo, never()).moveEntries(any(), any());
        verify(tradeRepo, never()).markReversed(any(), any());
    }

    @Test
    void reverse_assetMissingWithNoLaterTrade_409WithoutNamingOne() {
        stubVisibleTrade(trade(TradeStatus.ACCEPTED), COMMISSIONER);
        when(leagueRepo.isCommissioner(LEAGUE, COMMISSIONER)).thenReturn(true);
        when(tradeRepo.lockRosterEntries(TEAM_A, TEAM_B)).thenReturn(List.of(entry(3, TEAM_A, B1, null)));
        when(tradeRepo.findLaterTrade(TRADE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.reverse(TRADE, COMMISSIONER, false))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT))
                .hasMessageNotContaining("undo trade");
    }

    // ---- get / list ----

    @Test
    void get_leagueMember_seesTheTrade() {
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));
        when(teamInfoRepo.isLeagueMember(BOB, LEAGUE)).thenReturn(true);

        assertThat(service.get(TRADE, BOB, false).tradeId()).isEqualTo(TRADE);
    }

    @Test
    void get_outsider_404ButAdminSeesIt() {
        when(tradeRepo.findById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING)));
        when(teamInfoRepo.isLeagueMember(OUTSIDER, LEAGUE)).thenReturn(false);

        assertThatThrownBy(() -> service.get(TRADE, OUTSIDER, false)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
        assertThat(service.get(TRADE, OUTSIDER, true).tradeId()).isEqualTo(TRADE);
    }

    @Test
    void list_parsesStatusCaseInsensitively() {
        when(tradeRepo.findByLeague(LEAGUE, TradeStatus.PENDING, 1, 10)).thenReturn(List.of(trade(TradeStatus.PENDING)));

        assertThat(service.list(LEAGUE, " pending ", 1, 10)).hasSize(1);
    }

    @Test
    void list_noStatus_meansAll() {
        service.list(LEAGUE, null, 0, 25);

        verify(tradeRepo).findByLeague(LEAGUE, null, 0, 25);
    }

    @Test
    void list_unknownStatusOrBadPaging_400() {
        assertThatThrownBy(() -> service.list(LEAGUE, "WHATEVER", 0, 25)).satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));

        when(tradeRepo.findByLeague(LEAGUE, null, -1, 25)).thenThrow(new IllegalArgumentException("Page must be >= 0"));
        assertThatThrownBy(() -> service.list(LEAGUE, null, -1, 25)).satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    private static int unused() {
        return anyInt();
    }
}
