package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleService;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.FinalScoreDto;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.SchedulePairingDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportResultDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedAccountDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedGameDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedRosterPlayerDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedTeamDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ResolvedPlayerId;
import com.example.StartOrBenchAPI.users.UserRepository;
import com.example.StartOrBenchAPI.users.dto.ProviderAccountDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Links a user's Sleeper or ESPN account: fetch every league the request covers, save the account to the
 * user's profile, then write each league and its regular-season schedule. Deliberately not @Transactional — the fetch is slow third-party
 * HTTP that shouldn't hold a connection, and each league commits on its own so one bad league doesn't
 * roll back the rest.
 */
@Service
public class ThirdPartyImportService {

    private static final Logger log = LoggerFactory.getLogger(ThirdPartyImportService.class);

    private final FantasyProviderClientFactory clients;
    private final UserRepository userRepo;
    private final ThirdPartyImportRepository importRepo;
    private final ImportedScheduleService scheduleService;
    private final int season;

    public ThirdPartyImportService(FantasyProviderClientFactory clients,
                                   UserRepository userRepo,
                                   ThirdPartyImportRepository importRepo,
                                   ImportedScheduleService scheduleService,
                                   @Value("${thirdparty.season}") int season) {
        this.clients = clients;
        this.userRepo = userRepo;
        this.importRepo = importRepo;
        this.scheduleService = scheduleService;
        this.season = season;
    }

    /**
     * @throws IllegalArgumentException unknown provider, or a required field is missing from both the request and the profile
     * @throws org.springframework.web.server.ResponseStatusException from the provider client: 404 unknown Sleeper
     *         username / ESPN league, 400 ESPN rejected the cookies, 502 the provider is down or timed out
     * @throws org.springframework.dao.DuplicateKeyException another user already linked this account
     */
    public ImportResultDto importAccount(UUID userId, ImportRequestDto request) {
        String provider = request.provider() == null ? "" : request.provider().trim().toLowerCase(Locale.ROOT);
        FantasyProviderClient client = clients.forProvider(provider)
                .orElseThrow(() -> new IllegalArgumentException("Unknown provider: " + request.provider()));

        ImportRequestDto filled = fillFromProfile(userId, provider, request);
        requireFields(provider, filled);

        // fetch before saving anything, so a typo'd username or dead cookie never reaches the profile
        ImportedAccountDto account = client.fetchAccount(filled, season);
        saveToProfile(userId, provider, filled);

        Set<String> playerIds = account.leagues().stream()
                .flatMap(league -> league.teams().stream())
                .flatMap(team -> team.roster().stream())
                .map(ImportedRosterPlayerDto::providerPlayerId)
                .collect(Collectors.toSet());
        Map<String, ResolvedPlayerId> resolved = playerIds.isEmpty() ? Map.of() : importRepo.resolvePlayers(provider, playerIds);

        int imported = 0;
        int skipped = 0;
        for (ImportedLeagueDto league : account.leagues()) {
            try {
                long leagueId = importRepo.importLeague(userId, provider, account.providerUserId(), league, resolved);
                imported++;
                importSchedule(client, filled, leagueId, league);
            } catch (RuntimeException e) {
                log.error("Error importing {} league {}: {}", provider, league.externalId(), e.getMessage());
                skipped++;
            }
        }
        log.info("Imported {} of {} {} leagues for user {}.", imported, imported + skipped, provider, userId);
        return new ImportResultDto(imported, skipped);
    }

    /**
     * Stores the league's regular-season pairings, and the points and result of every game the provider has already
     * closed, so its matchups and history show right away instead of after the pipeline's next matchups run. Best
     * effort: a provider or write failure is logged and the league stays imported (the pipeline fills it in later).
     * Games with a team we didn't import (no owner) are left out.
     */
    private void importSchedule(FantasyProviderClient client, ImportRequestDto request, long leagueId,
                                ImportedLeagueDto league) {
        try {
            Map<Integer, UUID> teams = importRepo.teamIdsByProviderId(leagueId);
            List<ImportedGameDto> games = client.fetchSchedule(request, league).stream()
                    .filter(g -> teams.containsKey(g.homeTeamId())
                            && (g.awayTeamId() == null || teams.containsKey(g.awayTeamId())))
                    .toList();
            if (games.isEmpty()) {
                return;
            }
            scheduleService.replacePairings(games.stream()
                    .map(g -> new SchedulePairingDto(leagueId, league.season(), g.week(), teams.get(g.homeTeamId()),
                            g.awayTeamId() == null ? null : teams.get(g.awayTeamId())))
                    .toList());
            int finals = scheduleService.recordFinals(leagueId, league.season(), games.stream()
                    .filter(ImportedGameDto::finished)
                    .map(g -> new FinalScoreDto(g.week(), teams.get(g.homeTeamId()), BigDecimal.valueOf(g.homePoints()),
                            g.awayPoints() == null ? null : BigDecimal.valueOf(g.awayPoints())))
                    .toList());
            log.info("Imported {} games ({} finished) for league {}.", games.size(), finals, league.externalId());
        } catch (RuntimeException e) {
            log.warn("Couldn't import the schedule of league {}; the pipeline will fill it in: {}",
                    league.externalId(), e.getMessage());
        }
    }

    /** Blank account fields fall back to what the user saved last time. The ESPN league id never does. */
    private ImportRequestDto fillFromProfile(UUID userId, String provider, ImportRequestDto request) {
        ProviderAccountDto saved = userRepo.findProviderAccount(userId).orElse(new ProviderAccountDto(null, null, null));
        return new ImportRequestDto(
                provider,
                firstNonBlank(request.sleeperUsername(), saved.sleeperUsername()),
                request.espnLeagueId(),
                firstNonBlank(request.swid(), saved.espnSwid()),
                firstNonBlank(request.espnS2(), saved.espnS2()));
    }

    private static void requireFields(String provider, ImportRequestDto request) {
        switch (provider) {
            case "sleeper" -> {
                if (request.sleeperUsername() == null) {
                    throw new IllegalArgumentException("Sleeper username is required");
                }
            }
            case "espn" -> {
                if (request.espnLeagueId() == null) {
                    throw new IllegalArgumentException("ESPN league id is required");
                }
                if (request.swid() == null || request.espnS2() == null) {
                    throw new IllegalArgumentException("ESPN swid and espn_s2 are required");
                }
            }
            default -> { }
        }
    }

    private void saveToProfile(UUID userId, String provider, ImportRequestDto request) {
        switch (provider) {
            // Sleeper usernames are lowercase on Sleeper's side; storing them that way keeps the unique constraint meaningful
            case "sleeper" -> userRepo.updateSleeperUsername(userId, request.sleeperUsername().trim().toLowerCase(Locale.ROOT));
            case "espn" -> userRepo.updateEspnCredentials(userId, EspnClient.normalizeSwid(request.swid()), request.espnS2().trim());
            default -> { }
        }
    }

    private static String firstNonBlank(String value, String fallback) {
        if (value != null && !value.isBlank()) {
            return value;
        }
        return fallback == null || fallback.isBlank() ? null : fallback;
    }
}
