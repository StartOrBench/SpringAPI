package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.lock.LineupLockService;
import com.example.StartOrBenchAPI.fantasy.season.SeasonLeague;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeItemDto;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.OffsetDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Expires stale PENDING trades lazily, when they are read, listed or about to be acted on: no scheduler. A trade is
 * stale once it is older than {@code trades.pending-ttl-hours} or any of its assets is locked by a started game.
 * <p>
 * Every method runs in its own transaction, so the expiry survives when the request that found the stale trade is
 * rejected and rolled back. For the same reason callers must not hold the league row lock or the trade's row lock
 * when they call it (the expiry would wait on them): check expiry first, take locks after.
 */
@Service
public class TradeExpiryService {
    private final TradeRepository tradeRepo;
    private final SeasonRepository seasonRepo;
    private final LineupLockService lockService;
    private final LeagueEventRepository eventRepo;
    private final long ttlHours;

    public TradeExpiryService(TradeRepository tradeRepo, SeasonRepository seasonRepo, LineupLockService lockService,
                              LeagueEventRepository eventRepo,
                              @Value("${trades.pending-ttl-hours:48}") long ttlHours) {
        if (ttlHours <= 0) {
            throw new IllegalArgumentException("trades.pending-ttl-hours must be positive (got " + ttlHours + ")");
        }
        this.tradeRepo = tradeRepo;
        this.seasonRepo = seasonRepo;
        this.lockService = lockService;
        this.eventRepo = eventRepo;
        this.ttlHours = ttlHours;
    }

    /** Expires the trade if it is PENDING and stale. Returns true if it is now EXPIRED because of this call. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean expireIfStale(UUID tradeId) {
        TradeDto trade = tradeRepo.lockById(tradeId).orElse(null);
        return trade != null && expireIfStale(trade, null);
    }

    /** Expires every stale PENDING trade of the league; returns how many. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int expireStale(Long leagueId) {
        List<UUID> ids = tradeRepo.findPendingIds(leagueId);
        if (ids.isEmpty()) {
            return 0;
        }
        SeasonLeague league = seasonRepo.findLeague(leagueId).orElse(null);
        int expired = 0;
        for (UUID id : ids) {
            TradeDto trade = tradeRepo.lockById(id).orElse(null);
            if (trade != null && expireIfStale(trade, league)) {
                expired++;
            }
        }
        return expired;
    }

    private boolean expireIfStale(TradeDto trade, SeasonLeague known) {
        if (trade.status() != TradeStatus.PENDING) {
            return false;
        }
        String reason = null;
        OffsetDateTime now = lockService.now();
        if (!trade.createdAt().plusHours(ttlHours).isAfter(now)) {
            reason = "TIME_LIMIT";
        } else {
            SeasonLeague league = known != null ? known : seasonRepo.findLeague(trade.leagueId()).orElse(null);
            if (league != null && league.currentWeek() != null && "IN_SEASON".equals(league.status())
                    && anyAssetLocked(trade, league)) {
                reason = "ASSET_LOCKED";
            }
        }
        if (reason == null || !tradeRepo.markExpired(trade.tradeId())) {
            return false;
        }
        Map<String, Object> payload = new HashMap<>();
        payload.put("tradeId", trade.tradeId().toString());
        payload.put("proposerTeam", trade.proposerTeamName());
        payload.put("recipientTeam", trade.recipientTeamName());
        payload.put("reason", reason);
        payload.put("system", true);
        eventRepo.record(trade.leagueId(), LeagueEventType.TRADE_EXPIRED, null, null, false, payload);
        return true;
    }

    private boolean anyAssetLocked(TradeDto trade, SeasonLeague league) {
        List<UUID> players = trade.items().stream().map(TradeItemDto::playerId).filter(java.util.Objects::nonNull).toList();
        List<UUID> defs = trade.items().stream().map(TradeItemDto::defId).filter(java.util.Objects::nonNull).toList();
        return !lockService.lockedAmong(league.season(), league.currentWeek(), players, defs).isEmpty();
    }
}
