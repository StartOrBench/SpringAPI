package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.lock.LineupLockService;
import com.example.StartOrBenchAPI.fantasy.season.SeasonLeague;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeItemDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeExpiryServiceTest {

    @Mock private TradeRepository tradeRepo;
    @Mock private SeasonRepository seasonRepo;
    @Mock private LineupLockService lockService;
    @Mock private LeagueEventRepository eventRepo;
    private TradeExpiryService service;

    private static final Long LEAGUE = 7L;
    private static final UUID TRADE = new UUID(0, 0xe1);
    private static final UUID TEAM_A = new UUID(1, 1);
    private static final UUID TEAM_B = new UUID(2, 2);
    private static final UUID A1 = new UUID(0, 0xa1);
    private static final OffsetDateTime NOW = OffsetDateTime.parse("2026-10-10T12:00:00Z");

    @BeforeEach
    void setUp() {
        service = new TradeExpiryService(tradeRepo, seasonRepo, lockService, eventRepo, 48);
    }

    private TradeDto trade(TradeStatus status, OffsetDateTime createdAt) {
        return new TradeDto(TRADE, LEAGUE, TEAM_A, "Team A", TEAM_B, "Team B", status, null, createdAt, null, null,
                List.of(new TradeItemDto(TEAM_A, A1, null, "Alpha", "RB")));
    }

    @ParameterizedTest
    @ValueSource(longs = {0, -1, -48})
    void aNonPositiveTtlIsRejectedAtStartup(long hours) {
        assertThatThrownBy(() -> new TradeExpiryService(tradeRepo, seasonRepo, lockService, eventRepo, hours))
                .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("pending-ttl-hours");
    }

    @Test
    void aTradeOlderThanTheTtl_expires_withASystemEventAndNoActor() {
        when(lockService.now()).thenReturn(NOW);
        when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING, NOW.minusHours(48))));
        when(tradeRepo.markExpired(TRADE)).thenReturn(true);

        assertThat(service.expireIfStale(TRADE)).isTrue();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> payload = ArgumentCaptor.forClass(Map.class);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.TRADE_EXPIRED), eq(null), eq(null), eq(false), payload.capture());
        assertThat(payload.getValue()).containsEntry("system", true).containsEntry("reason", "TIME_LIMIT");
    }

    @Test
    void aTradeJustInsideTheTtlIsLeftAlone() {
        when(lockService.now()).thenReturn(NOW);
        when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING, NOW.minusHours(48).plusSeconds(1))));
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(
                new SeasonLeague(LEAGUE, "SOB", "DRAFT_COMPLETE", 2026, 2, null, null, null, null)));

        assertThat(service.expireIfStale(TRADE)).isFalse();
        verify(tradeRepo, never()).markExpired(any());
    }

    @Test
    void aFreshTradeWithALockedAssetInSeason_expires() {
        when(lockService.now()).thenReturn(NOW);
        when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING, NOW.minusHours(1))));
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(
                new SeasonLeague(LEAGUE, "SOB", "IN_SEASON", 2026, 2, 14, 5, 7, null)));
        when(lockService.lockedAmong(2026, 7, List.of(A1), List.of()))
                .thenReturn(new LineupLockService.Locked(Set.of(A1), Set.of()));
        when(tradeRepo.markExpired(TRADE)).thenReturn(true);

        assertThat(service.expireIfStale(TRADE)).isTrue();

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> payload = ArgumentCaptor.forClass(Map.class);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.TRADE_EXPIRED), eq(null), eq(null), anyBoolean(), payload.capture());
        assertThat(payload.getValue()).containsEntry("reason", "ASSET_LOCKED");
    }

    @Test
    void onlyPendingTradesExpire() {
        when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.ACCEPTED, NOW.minusDays(30))));

        assertThat(service.expireIfStale(TRADE)).isFalse();
        verify(tradeRepo, never()).markExpired(any());
        verify(eventRepo, never()).record(any(), any(), any(), any(), anyBoolean(), any());
    }

    @Test
    void ifSomeoneElseGotThereFirst_noSecondEvent() {
        when(lockService.now()).thenReturn(NOW);
        when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING, NOW.minusDays(9))));
        when(tradeRepo.markExpired(TRADE)).thenReturn(false);

        assertThat(service.expireIfStale(TRADE)).isFalse();
        verify(eventRepo, never()).record(any(), any(), any(), any(), anyBoolean(), any());
    }

    @Test
    void expireStale_walksTheLeaguesPendingTrades() {
        UUID other = new UUID(0, 0xe2);
        when(tradeRepo.findPendingIds(LEAGUE)).thenReturn(List.of(TRADE, other));
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.empty());
        when(lockService.now()).thenReturn(NOW);
        when(tradeRepo.lockById(TRADE)).thenReturn(Optional.of(trade(TradeStatus.PENDING, NOW.minusDays(5))));
        when(tradeRepo.lockById(other)).thenReturn(Optional.of(trade(TradeStatus.PENDING, NOW.minusHours(2))));
        when(tradeRepo.markExpired(TRADE)).thenReturn(true);

        assertThat(service.expireStale(LEAGUE)).isEqualTo(1);
    }
}
