package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedAccountDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedGameDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedRosterPlayerDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedTeamDto;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Sleeper's public, unauthenticated API. One username covers every league the user is in for a season:
 * username -> user_id -> leagues -> each league's rosters + users. Ports sleeper_fetch.py/sleeper_clean.py.
 */
@Component
public class SleeperClient implements FantasyProviderClient {

    private static final Logger log = LoggerFactory.getLogger(SleeperClient.class);
    private static final String BASE_URL = "https://api.sleeper.app/v1";

    private final RestClient restClient;

    public SleeperClient(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    @Override
    public String providerName() {
        return "sleeper";
    }

    @Override
    public ImportedAccountDto fetchAccount(ImportRequestDto request, int season) {
        String username = request.sleeperUsername();
        if (username == null || username.isBlank()) {
            throw new IllegalArgumentException("Sleeper username is required");
        }

        SleeperUser user = get("/user/{username}", new ParameterizedTypeReference<>() {}, username.trim());
        // Sleeper answers an unknown username with 200 and a literal null body
        if (user == null || user.userId() == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "No Sleeper user named " + username);
        }

        List<SleeperLeague> leagues = get("/user/{userId}/leagues/nfl/{season}",
                new ParameterizedTypeReference<>() {}, user.userId(), season);

        List<ImportedLeagueDto> imported = new ArrayList<>();
        for (SleeperLeague league : leagues == null ? List.<SleeperLeague>of() : leagues) {
            try {
                imported.add(fetchLeague(league, season));
            } catch (RuntimeException e) {
                // one bad league shouldn't sink the whole account
                log.error("Error fetching Sleeper league {}: {}", league.leagueId(), e.getMessage());
            }
        }
        log.info("Fetched {} of {} Sleeper leagues for {}.", imported.size(), leagues == null ? 0 : leagues.size(), username);
        return new ImportedAccountDto(user.userId(), imported);
    }

    private ImportedLeagueDto fetchLeague(SleeperLeague league, int season) {
        // both calls must succeed, so one league's rosters are never paired with another's users
        List<SleeperRoster> rosters = get("/league/{leagueId}/rosters", new ParameterizedTypeReference<>() {}, league.leagueId());
        List<SleeperLeagueUser> users = get("/league/{leagueId}/users", new ParameterizedTypeReference<>() {}, league.leagueId());

        Map<String, SleeperLeagueUser> usersById = (users == null ? List.<SleeperLeagueUser>of() : users).stream()
                .filter(u -> u.userId() != null)
                .collect(Collectors.toMap(SleeperLeagueUser::userId, Function.identity(), (a, b) -> a));

        List<ImportedTeamDto> teams = new ArrayList<>();
        for (SleeperRoster roster : rosters == null ? List.<SleeperRoster>of() : rosters) {
            SleeperLeagueUser owner = roster.ownerId() == null ? null : usersById.get(roster.ownerId());
            // owner_name is NOT NULL in fantasy_team_info, so ownerless teams can't be written
            if (owner == null || owner.displayName() == null) {
                log.warn("Skipping Sleeper team {} in league {}: no owner.", roster.rosterId(), league.leagueId());
                continue;
            }
            teams.add(toTeam(roster, owner));
        }

        return new ImportedLeagueDto(
                Long.parseLong(league.leagueId()),
                league.name(),
                season,
                rosterSize(league),
                league.totalRosters(),
                league.settings() == null || league.settings().leg() == null ? 1 : league.settings().leg(),
                league.draftId() == null ? null : Long.parseLong(league.draftId()),
                rosterConfig(league),
                teams);
    }

    /** Weeks start_week up to the week before playoff_week_start, one matchups call each; up to last_scored_leg are final. */
    @Override
    public List<ImportedGameDto> fetchSchedule(ImportRequestDto request, ImportedLeagueDto league) {
        SleeperLeague info = get("/league/{leagueId}", new ParameterizedTypeReference<>() {}, league.externalId());
        LeagueSettings settings = info == null ? null : info.settings();
        int first = settings == null || settings.startWeek() == null || settings.startWeek() == 0 ? 1 : settings.startWeek();
        int playoffs = settings == null || settings.playoffWeekStart() == null || settings.playoffWeekStart() == 0
                ? 19 : settings.playoffWeekStart();
        int scored = settings == null || settings.lastScoredLeg() == null ? 0 : settings.lastScoredLeg();

        List<ImportedGameDto> games = new ArrayList<>();
        for (int week = first; week < playoffs; week++) {
            List<SleeperMatchup> rows = get("/league/{leagueId}/matchups/{week}", new ParameterizedTypeReference<>() {},
                    league.externalId(), week);
            games.addAll(pairings(week, rows == null ? List.of() : rows, week <= scored));
        }
        return games;
    }

    /**
     * One week's games. Sleeper pairs two rosters under one matchup_id and has no home side, so the lower roster_id
     * is home; a roster alone under its matchup_id has a bye, and a null matchup_id means no game.
     */
    static List<ImportedGameDto> pairings(int week, List<SleeperMatchup> rows, boolean finished) {
        Map<Integer, List<SleeperMatchup>> byMatchup = new TreeMap<>();
        for (SleeperMatchup row : rows) {
            if (row.matchupId() != null) {
                byMatchup.computeIfAbsent(row.matchupId(), k -> new ArrayList<>()).add(row);
            }
        }
        List<ImportedGameDto> games = new ArrayList<>();
        for (List<SleeperMatchup> sides : byMatchup.values()) {
            sides.sort(Comparator.comparingInt(SleeperMatchup::rosterId));
            SleeperMatchup home = sides.getFirst(), away = sides.size() > 1 ? sides.get(1) : null;
            games.add(new ImportedGameDto(week, home.rosterId(), away == null ? null : away.rosterId(), points(home),
                    away == null ? null : points(away), finished));
        }
        return games;
    }

    private static ImportedTeamDto toTeam(SleeperRoster roster, SleeperLeagueUser owner) {
        String teamName = owner.metadata() == null ? null : owner.metadata().teamName();
        if (teamName == null) {
            teamName = "Team " + owner.displayName();
        }

        Set<String> starters = roster.starters() == null ? Set.of() : Set.copyOf(roster.starters());
        List<ImportedRosterPlayerDto> players = (roster.players() == null ? List.<String>of() : roster.players()).stream()
                .filter(Objects::nonNull)
                .map(p -> new ImportedRosterPlayerDto(p, starters.contains(p)))
                .toList();

        RosterSettings settings = roster.settings() == null ? new RosterSettings(0, 0, 0) : roster.settings();
        return new ImportedTeamDto(
                roster.rosterId(),
                roster.ownerId(),
                teamName,
                owner.displayName(),
                settings.wins(),
                settings.losses(),
                // matches the Python pipeline, which stores whole fpts and ignores fpts_decimal
                BigDecimal.valueOf(settings.fpts()),
                players);
    }

    /** Every slot a roster can hold: starters + bench (roster_positions) plus IR (reserve_slots) and taxi squad. */
    private static int rosterSize(SleeperLeague league) {
        int positions = league.rosterPositions() == null ? 0 : league.rosterPositions().size();
        LeagueSettings settings = league.settings();
        if (settings == null) {
            return positions;
        }
        return positions
                + (settings.reserveSlots() == null ? 0 : settings.reserveSlots())
                + (settings.taxiSlots() == null ? 0 : settings.taxiSlots());
    }

    /**
     * Counts roster_positions into our slot shape. Every RB/WR/TE flex variant counts as flex; IR and taxi
     * count as bench; IDP slots (DL, LB, DB, IDP_FLEX) are dropped. Null when Sleeper sent no positions.
     */
    private static RosterConfig rosterConfig(SleeperLeague league) {
        if (league.rosterPositions() == null) {
            return null;
        }
        int qb = 0, rb = 0, wr = 0, te = 0, flex = 0, superflex = 0, k = 0, def = 0, bench = 0;
        for (String position : league.rosterPositions()) {
            switch (position) {
                case "QB" -> qb++;
                case "RB" -> rb++;
                case "WR" -> wr++;
                case "TE" -> te++;
                case "FLEX", "WRRB_FLEX", "REC_FLEX" -> flex++;
                case "SUPER_FLEX" -> superflex++;
                case "K" -> k++;
                case "DEF" -> def++;
                case "BN" -> bench++;
                default -> { }
            }
        }
        LeagueSettings settings = league.settings();
        if (settings != null) {
            bench += (settings.reserveSlots() == null ? 0 : settings.reserveSlots())
                    + (settings.taxiSlots() == null ? 0 : settings.taxiSlots());
        }
        return new RosterConfig(qb, rb, wr, te, flex, superflex, k, def, rosterSize(league), bench);
    }

    private <T> T get(String path, ParameterizedTypeReference<T> type, Object... uriVariables) {
        try {
            return restClient.get().uri(BASE_URL + path, uriVariables).retrieve().body(type);
        } catch (RestClientException e) {
            log.error("Sleeper request failed: {}", path, e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Sleeper couldn't be reached. Try again in a few minutes.", e);
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SleeperUser(@JsonProperty("user_id") String userId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SleeperLeague(
            @JsonProperty("league_id") String leagueId,
            String name,
            @JsonProperty("total_rosters") int totalRosters,
            @JsonProperty("draft_id") String draftId,
            @JsonProperty("roster_positions") List<String> rosterPositions,
            LeagueSettings settings) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record LeagueSettings(
            @JsonProperty("reserve_slots") Integer reserveSlots,
            @JsonProperty("taxi_slots") Integer taxiSlots,
            Integer leg,
            @JsonProperty("start_week") Integer startWeek,
            @JsonProperty("playoff_week_start") Integer playoffWeekStart,
            @JsonProperty("last_scored_leg") Integer lastScoredLeg) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SleeperMatchup(@JsonProperty("roster_id") int rosterId, @JsonProperty("matchup_id") Integer matchupId,
                          Double points) {}

    private static double points(SleeperMatchup side) {
        return side.points() == null ? 0 : side.points();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SleeperRoster(
            @JsonProperty("roster_id") int rosterId,
            @JsonProperty("owner_id") String ownerId,
            List<String> players,
            List<String> starters,
            RosterSettings settings) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RosterSettings(int wins, int losses, int fpts) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record SleeperLeagueUser(
            @JsonProperty("user_id") String userId,
            @JsonProperty("display_name") String displayName,
            UserMetadata metadata) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record UserMetadata(@JsonProperty("team_name") String teamName) {}
}
