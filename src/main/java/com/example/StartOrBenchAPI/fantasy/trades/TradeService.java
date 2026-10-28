package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.fantasy.draft.DraftRepository;
import com.example.StartOrBenchAPI.fantasy.draft.DraftStatus;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.lock.LineupLockService;
import com.example.StartOrBenchAPI.fantasy.season.SeasonLeague;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.ProposeTradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeAssetsDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeItemDto;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Trades between two teams of a native league: propose, accept, decline, cancel, and the commissioner's undo.
 * Accepting executes the trade immediately by moving the roster entries between the teams. Every state-changing
 * method is one transaction that changes the trade and rosters and appends the matching league event together.
 * <p>
 * Who can do what is decided here (it depends on the trade's teams): only the recipient's owner accepts or
 * declines, only the proposer's owner cancels, only the commissioner or an admin reverses. Anyone outside the
 * league gets a 404 for a trade, so ids can't be probed.
 * During the season a trade can't include a player or defense whose NFL game this week has started (409), and a
 * pending trade that is too old or has such an asset expires on its own (see {@link TradeExpiryService}). Lock order
 * for accept and reverse: league row, then the trade row, then the roster rows.
 * Throws ResponseStatusException: 400 bad request, 403 not allowed for you, 404 not found, 409 not allowed in this state.
 */
@Service
public class TradeService {
    private final TradeRepository tradeRepo;
    private final TeamInfoRepository teamInfoRepo;
    private final FantasyLeagueRepository leagueRepo;
    private final DraftRepository draftRepo;
    private final LeagueEventRepository eventRepo;
    private final SeasonRepository seasonRepo;
    private final LineupLockService lockService;
    private final TradeExpiryService expiry;

    public TradeService(
            TradeRepository tradeRepo,
            TeamInfoRepository teamInfoRepo,
            FantasyLeagueRepository leagueRepo,
            DraftRepository draftRepo,
            LeagueEventRepository eventRepo,
            SeasonRepository seasonRepo,
            LineupLockService lockService,
            TradeExpiryService expiry) {
        this.tradeRepo = tradeRepo;
        this.teamInfoRepo = teamInfoRepo;
        this.leagueRepo = leagueRepo;
        this.draftRepo = draftRepo;
        this.eventRepo = eventRepo;
        this.seasonRepo = seasonRepo;
        this.lockService = lockService;
        this.expiry = expiry;
    }

    /**
     * Offers a trade from the caller's team in the league to another team. The assets on each side must be on
     * that side's roster right now (they're checked again when the trade is accepted). 400 for a bad offer
     * (empty, duplicates, assets not on the roster, trading with yourself); 403 if the caller has no team in
     * the league; 404 no such league or recipient; 409 for an imported league, while the draft is running, or if an
     * asset is locked because its NFL game this week has started.
     */
    @Transactional
    public TradeDto propose(Long leagueId, UUID actorId, ProposeTradeDto request) {
        FantasyLeagueDto league = leagueRepo.findById(leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));
        if (!"SOB".equals(league.provider())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Trades for imported leagues happen on their provider");
        }
        requireNoDraftInProgress(leagueId);

        TeamInfoDto proposer = teamInfoRepo.findByUserIdAndLeagueId(actorId, leagueId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "You don't have a team in this league"));
        TeamInfoDto recipient = teamInfoRepo.findById(request.recipientTeamId())
                .filter(t -> leagueId.equals(t.leagueId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Recipient team not found in this league"));
        if (recipient.userTeamId().equals(proposer.userTeamId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "You can't trade with yourself");
        }

        TradeAssetsDto give = request.giveOrEmpty();
        TradeAssetsDto receive = request.receiveOrEmpty();
        if (give.players().size() + give.defs().size() + receive.players().size() + receive.defs().size() == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A trade needs at least one player or defense");
        }
        requireNoDuplicates(give);
        requireNoDuplicates(receive);

        List<RosterEntryRef> entries = tradeRepo.findRosterEntries(proposer.userTeamId(), recipient.userTeamId());
        List<NewTradeItem> items = new ArrayList<>();
        addItems(items, proposer.userTeamId(), give, entries, "your");
        addItems(items, recipient.userTeamId(), receive, entries, "the other team's");

        requireAssetsUnlocked(seasonRepo.findLeague(leagueId).orElse(null),
                items.stream().map(NewTradeItem::playerId).filter(java.util.Objects::nonNull).toList(),
                items.stream().map(NewTradeItem::defId).filter(java.util.Objects::nonNull).toList(), null);

        UUID tradeId = tradeRepo.insertTrade(leagueId, proposer.userTeamId(), recipient.userTeamId(), actorId,
                request.message() == null || request.message().isBlank() ? null : request.message().strip());
        tradeRepo.insertItems(tradeId, items);

        TradeDto trade = load(tradeId);
        eventRepo.record(leagueId, LeagueEventType.TRADE_PROPOSED, actorId, recipient.userId(), false, payload(trade));
        return trade;
    }

    /**
     * The recipient's owner accepts: the trade runs now and the players change teams (arriving on the bench).
     * 403 unless you own the receiving team; 404 for outsiders; 409 if the trade isn't pending, the draft is
     * running, an asset has since left the team that was giving it, an asset is locked by a started game, the trade has
     * expired, or a team would end up over the roster limit.
     */
    @Transactional
    public TradeDto accept(UUID tradeId, UUID actorId, boolean admin) {
        Action action = loadForAction(tradeId, actorId, admin, true, true);
        TradeDto trade = action.trade();
        TeamInfoDto proposer = team(trade.proposerTeamId());
        TeamInfoDto recipient = team(trade.recipientTeamId());
        if (!actorId.equals(recipient.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner of the receiving team can accept a trade");
        }
        requirePending(trade);
        requireNoDraftInProgress(trade.leagueId());
        requireTradeUnlocked(action.season(), trade);

        FantasyLeagueDto league = leagueRepo.findById(trade.leagueId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "League not found"));
        List<RosterEntryRef> entries = tradeRepo.lockRosterEntries(trade.proposerTeamId(), trade.recipientTeamId());

        // everything must still be with the team that was giving it up
        List<Integer> fromProposer = new ArrayList<>();
        List<Integer> fromRecipient = new ArrayList<>();
        for (TradeItemDto item : trade.items()) {
            RosterEntryRef entry = entryOnTeam(entries, item, item.fromTeamId())
                    .orElseThrow(() -> new ResponseStatusException(HttpStatus.CONFLICT,
                            item.name() + " is no longer on the team that was giving them up; propose a new trade"));
            (item.fromTeamId().equals(trade.proposerTeamId()) ? fromProposer : fromRecipient).add(entry.id());
        }

        // no add/drop yet, so a team over the limit couldn't fix it: the sides have to balance out
        long proposerCount = entries.stream().filter(e -> e.teamId().equals(trade.proposerTeamId())).count();
        long recipientCount = entries.stream().filter(e -> e.teamId().equals(trade.recipientTeamId())).count();
        long proposerAfter = proposerCount - fromProposer.size() + fromRecipient.size();
        long recipientAfter = recipientCount - fromRecipient.size() + fromProposer.size();
        if (proposerAfter > league.rosterSize() || recipientAfter > league.rosterSize()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "That would put a team over the roster limit of " + league.rosterSize()
                            + "; the two sides need to send a similar number of players");
        }

        tradeRepo.moveEntries(trade.recipientTeamId(), fromProposer);
        tradeRepo.moveEntries(trade.proposerTeamId(), fromRecipient);
        tradeRepo.markResponded(tradeId, TradeStatus.ACCEPTED);
        repairLineups(action.season(), trade);

        eventRepo.record(trade.leagueId(), LeagueEventType.TRADE_ACCEPTED, actorId, proposer.userId(), false, payload(trade));
        return load(tradeId);
    }

    /** The recipient's owner turns the trade down. 403 unless you own the receiving team; 404 outsiders; 409 not pending. */
    @Transactional
    public TradeDto decline(UUID tradeId, UUID actorId, boolean admin) {
        TradeDto trade = loadForAction(tradeId, actorId, admin, false, true).trade();
        TeamInfoDto proposer = team(trade.proposerTeamId());
        TeamInfoDto recipient = team(trade.recipientTeamId());
        if (!actorId.equals(recipient.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner of the receiving team can decline a trade");
        }
        requirePending(trade);

        tradeRepo.markResponded(tradeId, TradeStatus.DECLINED);
        eventRepo.record(trade.leagueId(), LeagueEventType.TRADE_DECLINED, actorId, proposer.userId(), false, payload(trade));
        return load(tradeId);
    }

    /** The proposer's owner withdraws a pending offer. 403 unless you own the proposing team; 404 outsiders; 409 not pending. */
    @Transactional
    public TradeDto cancel(UUID tradeId, UUID actorId, boolean admin) {
        TradeDto trade = loadForAction(tradeId, actorId, admin, false, true).trade();
        TeamInfoDto proposer = team(trade.proposerTeamId());
        TeamInfoDto recipient = team(trade.recipientTeamId());
        if (!actorId.equals(proposer.userId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the owner of the proposing team can cancel a trade");
        }
        requirePending(trade);

        tradeRepo.markResponded(tradeId, TradeStatus.CANCELLED);
        eventRepo.record(trade.leagueId(), LeagueEventType.TRADE_CANCELLED, actorId, recipient.userId(), false, payload(trade));
        return load(tradeId);
    }

    /**
     * The commissioner (or an admin) undoes an accepted trade: every player goes back to the team that gave
     * them up, onto the bench. Only possible while they're all still where the trade put them; if a later
     * accepted trade moved any of them, that trade has to be undone first (the error names it).
     * 403 unless commissioner/admin; 404 outsiders; 409 if the trade isn't accepted, can't be undone, or an asset is
     * locked by a started game.
     */
    @Transactional
    public TradeDto reverse(UUID tradeId, UUID actorId, boolean admin) {
        Action action = loadForAction(tradeId, actorId, admin, true, false);
        TradeDto trade = action.trade();
        if (!admin && !leagueRepo.isCommissioner(trade.leagueId(), actorId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Only the commissioner can undo a trade");
        }
        if (trade.status() != TradeStatus.ACCEPTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Only an accepted trade can be undone; this one is " + trade.status());
        }
        requireTradeUnlocked(action.season(), trade);

        List<RosterEntryRef> entries = tradeRepo.lockRosterEntries(trade.proposerTeamId(), trade.recipientTeamId());
        List<Integer> backToProposer = new ArrayList<>();
        List<Integer> backToRecipient = new ArrayList<>();
        for (TradeItemDto item : trade.items()) {
            UUID nowOn = item.fromTeamId().equals(trade.proposerTeamId()) ? trade.recipientTeamId() : trade.proposerTeamId();
            RosterEntryRef entry = entryOnTeam(entries, item, nowOn).orElseThrow(() -> cannotUndo(tradeId, item));
            (item.fromTeamId().equals(trade.proposerTeamId()) ? backToProposer : backToRecipient).add(entry.id());
        }

        tradeRepo.moveEntries(trade.proposerTeamId(), backToProposer);
        tradeRepo.moveEntries(trade.recipientTeamId(), backToRecipient);
        tradeRepo.markReversed(tradeId, actorId);
        repairLineups(action.season(), trade);

        eventRepo.record(trade.leagueId(), LeagueEventType.TRADE_REVERSED, actorId, null, false, payload(trade));
        return load(tradeId);
    }

    /** One trade, for anyone in its league (or an admin); 404 otherwise. */
    @Transactional(readOnly = true)
    public TradeDto get(UUID tradeId, UUID actorId, boolean admin) {
        TradeDto trade = loadVisible(tradeId, actorId, admin, false);
        if (trade.status() == TradeStatus.PENDING && expiry.expireIfStale(tradeId)) {
            return load(tradeId);
        }
        return trade;
    }

    /**
     * A page of the league's trades, newest first, optionally filtered by status (PENDING, ACCEPTED, DECLINED,
     * CANCELLED, REVERSED, EXPIRED). 400 for an unknown status or bad paging.
     */
    @Transactional(readOnly = true)
    public List<TradeDto> list(Long leagueId, String status, int page, int size) {
        TradeStatus filter = null;
        if (status != null && !status.isBlank()) {
            try {
                filter = TradeStatus.valueOf(status.strip().toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown status: " + status);
            }
        }
        expiry.expireStale(leagueId);
        try {
            return tradeRepo.findByLeague(leagueId, filter, page, size);
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, e.getMessage());
        }
    }

    /** The trade, and the league's season state when its row lock was taken (null if not locked). */
    private record Action(TradeDto trade, SeasonLeague season) {}

    /**
     * Loads a trade for a state change. Order matters: the visibility check (404) comes first; then a stale trade is
     * expired in its own transaction (no locks held yet, or the expiry would wait on them); then, if asked, the
     * league row is locked (the same lock settlement and lineup writes take); and only then the trade row.
     */
    private Action loadForAction(UUID tradeId, UUID actorId, boolean admin, boolean lockLeague, boolean checkExpiry) {
        TradeDto seen = loadVisible(tradeId, actorId, admin, false);
        if (checkExpiry && seen.status() == TradeStatus.PENDING && expiry.expireIfStale(tradeId)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This trade has expired");
        }
        SeasonLeague season = lockLeague ? seasonRepo.lockLeague(seen.leagueId()).orElse(null) : null;
        return new Action(loadVisible(tradeId, actorId, admin, true), season);
    }

    private static boolean inSeason(SeasonLeague season) {
        return season != null && "IN_SEASON".equals(season.status()) && season.currentWeek() != null;
    }

    /** 409 if any item of the trade is locked (its NFL team's game this week has started). */
    private void requireTradeUnlocked(SeasonLeague season, TradeDto trade) {
        requireAssetsUnlocked(season,
                trade.items().stream().map(TradeItemDto::playerId).filter(java.util.Objects::nonNull).toList(),
                trade.items().stream().map(TradeItemDto::defId).filter(java.util.Objects::nonNull).toList(), trade);
    }

    private void requireAssetsUnlocked(SeasonLeague season, Collection<UUID> players, Collection<UUID> defs, TradeDto named) {
        if (!inSeason(season)) {
            return;
        }
        LineupLockService.Locked locked = lockService.lockedAmong(season.season(), season.currentWeek(), players, defs);
        if (locked.isEmpty()) {
            return;
        }
        String who = named == null ? "a player or defense in this trade" : named.items().stream()
                .filter(i -> (i.playerId() != null && locked.hasPlayer(i.playerId())) || (i.defId() != null && locked.hasDef(i.defId())))
                .map(TradeItemDto::name).reduce((a, b) -> a + ", " + b).orElse("a player or defense in this trade");
        throw new ResponseStatusException(HttpStatus.CONFLICT,
                who + " is locked: their game this week has started, so they can't be traded until the week rolls over");
    }

    /**
     * After a trade moves players, rebuilds both teams' lineup for the current week from their rosters: the traded-away
     * starters leave the sender's lineup and arrive as bench players on the receiver's (moveEntries benches them).
     * Same transaction as the move, so the weekly lineup and the roster never disagree.
     */
    private void repairLineups(SeasonLeague season, TradeDto trade) {
        if (!inSeason(season)) {
            return;
        }
        seasonRepo.snapshotLineup(trade.proposerTeamId(), season.season(), season.currentWeek());
        seasonRepo.snapshotLineup(trade.recipientTeamId(), season.season(), season.currentWeek());
    }

    private void requireNoDraftInProgress(Long leagueId) {
        boolean running = draftRepo.findByLeague(leagueId).map(d -> d.status() == DraftStatus.IN_PROGRESS).orElse(false);
        if (running) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Trades are closed while the draft is in progress");
        }
    }

    private static void requirePending(TradeDto trade) {
        if (trade.status() != TradeStatus.PENDING) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "This trade is already " + trade.status());
        }
    }

    private static void requireNoDuplicates(TradeAssetsDto side) {
        if (new HashSet<>(side.players()).size() != side.players().size()
                || new HashSet<>(side.defs()).size() != side.defs().size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Each player or defense can be listed once");
        }
    }

    /** Adds one item per asset of the side, requiring each to be on that team's roster now. */
    private static void addItems(List<NewTradeItem> items, UUID teamId, TradeAssetsDto side,
                                 List<RosterEntryRef> entries, String whose) {
        for (UUID playerId : side.players()) {
            requireOnRoster(entries, teamId, playerId, null, "The player " + playerId + " isn't on " + whose + " roster");
            items.add(new NewTradeItem(teamId, playerId, null));
        }
        for (UUID defId : side.defs()) {
            requireOnRoster(entries, teamId, null, defId, "The defense " + defId + " isn't on " + whose + " roster");
            items.add(new NewTradeItem(teamId, null, defId));
        }
    }

    private static void requireOnRoster(List<RosterEntryRef> entries, UUID teamId, UUID playerId, UUID defId, String message) {
        boolean found = entries.stream().anyMatch(e -> e.teamId().equals(teamId) && e.holds(playerId, defId));
        if (!found) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
        }
    }

    private static Optional<RosterEntryRef> entryOnTeam(List<RosterEntryRef> entries, TradeItemDto item, UUID teamId) {
        return entries.stream().filter(e -> e.teamId().equals(teamId) && e.holds(item.playerId(), item.defId())).findFirst();
    }

    private ResponseStatusException cannotUndo(UUID tradeId, TradeItemDto item) {
        String reason = item.name() + " is no longer where this trade put them";
        return new ResponseStatusException(HttpStatus.CONFLICT, tradeRepo.findLaterTrade(tradeId)
                .map(later -> reason + "; undo trade " + later + " first")
                .orElse(reason));
    }

    /** Loads the trade, 404 unless the caller is in its league (or an admin). */
    private TradeDto loadVisible(UUID tradeId, UUID actorId, boolean admin, boolean lock) {
        Optional<TradeDto> found = lock ? tradeRepo.lockById(tradeId) : tradeRepo.findById(tradeId);
        return found
                .filter(t -> admin || teamInfoRepo.isLeagueMember(actorId, t.leagueId()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Trade not found"));
    }

    private TradeDto load(UUID tradeId) {
        return tradeRepo.findById(tradeId).orElseThrow(() -> new IllegalStateException("Trade vanished: " + tradeId));
    }

    private TeamInfoDto team(UUID teamId) {
        return teamInfoRepo.findById(teamId).orElseThrow(() -> new IllegalStateException("Team vanished: " + teamId));
    }

    /** Event payload: the two team names and what each side gives, as names (snapshots). */
    private static Map<String, Object> payload(TradeDto trade) {
        List<String> proposerGives = trade.items().stream()
                .filter(i -> i.fromTeamId().equals(trade.proposerTeamId())).map(TradeItemDto::name).toList();
        List<String> recipientGives = trade.items().stream()
                .filter(i -> i.fromTeamId().equals(trade.recipientTeamId())).map(TradeItemDto::name).toList();
        return Map.of(
                "tradeId", trade.tradeId().toString(),
                "proposerTeam", trade.proposerTeamName(),
                "recipientTeam", trade.recipientTeamName(),
                "proposerGives", proposerGives,
                "recipientGives", recipientGives);
    }
}
