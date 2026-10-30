package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedAccountDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedGameDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedRosterPlayerDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedTeamDto;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * ESPN's unofficial fantasy v3 API — the same endpoint the Python espn_api library wraps. Private leagues
 * need the user's SWID and espn_s2 cookies, and there's no "list my leagues" call, so each import is one
 * league id. Ports espn_fetch_clean.clean_espn_league.
 */
@Component
public class EspnClient implements FantasyProviderClient {

    private static final Logger log = LoggerFactory.getLogger(EspnClient.class);
    private static final String LEAGUE_URL = "https://lm-api-reads.fantasy.espn.com/apis/v3/games/ffl/seasons/{season}"
            + "/segments/0/leagues/{leagueId}?view=mTeam&view=mRoster&view=mSettings&view=mStatus";
    private static final String SCHEDULE_URL = "https://lm-api-reads.fantasy.espn.com/apis/v3/games/ffl/seasons/{season}"
            + "/segments/0/leagues/{leagueId}?view=mMatchupScore";

    private static final int BENCH_SLOT = 20;
    private static final int IR_SLOT = 21;

    // espn_api.football.constant.PRO_TEAM_MAP; d/st player ids are -(16000 + proTeamId)
    private static final Map<Integer, String> PRO_TEAM_MAP = Map.ofEntries(
            Map.entry(1, "ATL"), Map.entry(2, "BUF"), Map.entry(3, "CHI"), Map.entry(4, "CIN"),
            Map.entry(5, "CLE"), Map.entry(6, "DAL"), Map.entry(7, "DEN"), Map.entry(8, "DET"),
            Map.entry(9, "GB"), Map.entry(10, "TEN"), Map.entry(11, "IND"), Map.entry(12, "KC"),
            Map.entry(13, "LV"), Map.entry(14, "LAR"), Map.entry(15, "MIA"), Map.entry(16, "MIN"),
            Map.entry(17, "NE"), Map.entry(18, "NO"), Map.entry(19, "NYG"), Map.entry(20, "NYJ"),
            Map.entry(21, "PHI"), Map.entry(22, "ARI"), Map.entry(23, "PIT"), Map.entry(24, "LAC"),
            Map.entry(25, "SF"), Map.entry(26, "SEA"), Map.entry(27, "TB"), Map.entry(28, "WSH"),
            Map.entry(29, "CAR"), Map.entry(30, "JAX"), Map.entry(33, "BAL"), Map.entry(34, "HOU"));
    // espn abbreviations that disagree with nfl_team_info.team_key
    private static final Map<String, String> TEAM_KEY_OVERRIDES = Map.of("WSH", "WAS");

    private final RestClient restClient;

    public EspnClient(RestClient.Builder builder) {
        this.restClient = builder.build();
    }

    @Override
    public String providerName() {
        return "espn";
    }

    /** SWIDs arrive with or without braces and in either case; ESPN member ids are "{UPPERCASE}". */
    public static String normalizeSwid(String swid) {
        return swid.trim().replace("{", "").replace("}", "").toUpperCase(Locale.ROOT);
    }

    @Override
    public ImportedAccountDto fetchAccount(ImportRequestDto request, int season) {
        if (request.espnLeagueId() == null) {
            throw new IllegalArgumentException("ESPN league id is required");
        }
        if (request.swid() == null || request.swid().isBlank() || request.espnS2() == null || request.espnS2().isBlank()) {
            throw new IllegalArgumentException("ESPN swid and espn_s2 are required");
        }
        String swid = normalizeSwid(request.swid());

        EspnLeague league;
        try {
            league = restClient.get()
                    .uri(LEAGUE_URL, season, request.espnLeagueId())
                    .header(HttpHeaders.COOKIE, "SWID={" + swid + "}; espn_s2=" + request.espnS2().trim())
                    .retrieve()
                    .body(EspnLeague.class);
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden e) {
            // ESPN answers bad cookies and leagues the user isn't in the same way
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "ESPN rejected the credentials, or they can't access league " + request.espnLeagueId());
        } catch (HttpClientErrorException.NotFound e) {
            throw leagueNotFound(request.espnLeagueId(), season);
        } catch (RestClientException e) {
            log.error("ESPN request failed for league {}", request.espnLeagueId(), e);
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "ESPN couldn't be reached. Try again in a few minutes.", e);
        }
        if (league == null) {
            throw leagueNotFound(request.espnLeagueId(), season);
        }

        return new ImportedAccountDto(swid, List.of(toLeague(league, request.espnLeagueId(), season)));
    }

    /** The whole season's schedule in one request; ESPN marks home and away itself. */
    @Override
    public List<ImportedGameDto> fetchSchedule(ImportRequestDto request, ImportedLeagueDto league) {
        EspnSchedule body = restClient.get()
                .uri(SCHEDULE_URL, league.season(), league.externalId())
                .header(HttpHeaders.COOKIE, "SWID={" + normalizeSwid(request.swid()) + "}; espn_s2=" + request.espnS2().trim())
                .retrieve()
                .body(EspnSchedule.class);
        return games(body == null || body.schedule() == null ? List.of() : body.schedule());
    }

    /** Regular-season entries (playoffTierType NONE) as games; a missing away side is a bye; decided once winner is set. */
    static List<ImportedGameDto> games(List<ScheduleEntry> schedule) {
        return schedule.stream()
                .filter(e -> e.playoffTierType() == null || "NONE".equals(e.playoffTierType()))
                .filter(e -> e.home() != null)
                .map(e -> new ImportedGameDto(e.matchupPeriodId(), e.home().teamId(),
                        e.away() == null ? null : e.away().teamId(), e.home().points(),
                        e.away() == null ? null : e.away().points(),
                        e.winner() != null && !"UNDECIDED".equals(e.winner())))
                .toList();
    }

    private static ResponseStatusException leagueNotFound(long leagueId, int season) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, "No ESPN league " + leagueId + " for " + season);
    }

    private static ImportedLeagueDto toLeague(EspnLeague league, long leagueId, int season) {
        Map<String, String> displayNames = (league.members() == null ? List.<Member>of() : league.members()).stream()
                .filter(m -> m.id() != null)
                .collect(Collectors.toMap(m -> normalizeSwid(m.id()), m -> String.valueOf(m.displayName()), (a, b) -> a));

        List<Team> rawTeams = league.teams() == null ? List.of() : league.teams();
        List<ImportedTeamDto> teams = new ArrayList<>();
        for (Team team : rawTeams) {
            // owner_name is NOT NULL in fantasy_team_info, so an ownerless team can't be written
            if (team.owners() == null || team.owners().isEmpty()) {
                log.warn("Skipping ESPN team {} in league {}: no owner.", team.id(), leagueId);
                continue;
            }
            teams.add(toTeam(team, displayNames));
        }

        Settings settings = league.settings();
        Map<String, Integer> slotCounts = settings == null || settings.rosterSettings() == null
                ? null
                : settings.rosterSettings().lineupSlotCounts();
        int rosterSize = slotCounts == null ? 0 : slotCounts.values().stream().mapToInt(Integer::intValue).sum();

        return new ImportedLeagueDto(
                leagueId,
                settings == null ? null : settings.name(),
                season,
                rosterSize,
                rawTeams.size(),
                league.status() == null ? null : league.status().currentMatchupPeriod(),
                0L,
                slotCounts == null ? null : rosterConfig(slotCounts, rosterSize),
                teams);
    }

    /**
     * Counts lineupSlotCounts (keyed by ESPN slot id, espn_api's POSITION_MAP) into our slot shape. RB/WR, WR/TE
     * and RB/WR/TE count as flex, OP as superflex, IR as bench; IDP, punter and head coach slots are dropped.
     */
    private static RosterConfig rosterConfig(Map<String, Integer> slotCounts, int rosterSize) {
        int qb = 0, rb = 0, wr = 0, te = 0, flex = 0, superflex = 0, k = 0, def = 0, bench = 0;
        for (Map.Entry<String, Integer> slot : slotCounts.entrySet()) {
            int count = slot.getValue() == null ? 0 : slot.getValue();
            switch (slot.getKey()) {
                case "0", "1" -> qb += count;          // QB, TQB
                case "2" -> rb += count;
                case "4" -> wr += count;
                case "6" -> te += count;
                case "3", "5", "23" -> flex += count;  // RB/WR, WR/TE, RB/WR/TE
                case "7" -> superflex += count;        // OP
                case "16" -> def += count;             // D/ST
                case "17" -> k += count;
                case "20", "21" -> bench += count;     // BE, IR
                default -> { }
            }
        }
        return new RosterConfig(qb, rb, wr, te, flex, superflex, k, def, rosterSize, bench);
    }

    private static ImportedTeamDto toTeam(Team team, Map<String, String> displayNames) {
        String ownerId = normalizeSwid(team.owners().getFirst());
        TeamRecord.Overall overall = team.record() == null || team.record().overall() == null
                ? new TeamRecord.Overall(0, 0, 0.0)
                : team.record().overall();

        List<ImportedRosterPlayerDto> roster = team.roster() == null || team.roster().entries() == null
                ? List.of()
                : team.roster().entries().stream()
                        .map(e -> new ImportedRosterPlayerDto(playerKey(e.playerId()),
                                e.lineupSlotId() != BENCH_SLOT && e.lineupSlotId() != IR_SLOT))
                        .toList();

        return new ImportedTeamDto(
                team.id(),
                ownerId,
                teamName(team),
                displayNames.getOrDefault(ownerId, ownerId),
                overall.wins(),
                overall.losses(),
                BigDecimal.valueOf(overall.pointsFor()).setScale(2, RoundingMode.HALF_UP),
                roster);
    }

    /** Older leagues have location + nickname instead of name. */
    private static String teamName(Team team) {
        if (team.name() != null && !team.name().isBlank()) {
            return team.name();
        }
        return ((team.location() == null ? "" : team.location()) + " " + (team.nickname() == null ? "" : team.nickname())).trim();
    }

    /** ESPN gives d/st a negative synthetic id; write the team abbreviation instead, like Sleeper does. */
    private static String playerKey(long playerId) {
        if (playerId >= 0) {
            return Long.toString(playerId);
        }
        String abbr = PRO_TEAM_MAP.get((int) (-playerId - 16000));
        return abbr == null ? Long.toString(playerId) : TEAM_KEY_OVERRIDES.getOrDefault(abbr, abbr);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EspnLeague(Settings settings, Status status, List<Member> members, List<Team> teams) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Settings(String name, RosterSettings rosterSettings) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record RosterSettings(Map<String, Integer> lineupSlotCounts) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Status(Integer currentMatchupPeriod) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Member(String id, String displayName) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Team(int id, String name, String location, String nickname, List<String> owners,
                        TeamRecord record, Roster roster) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record TeamRecord(Overall overall) {
        @JsonIgnoreProperties(ignoreUnknown = true)
        private record Overall(int wins, int losses, double pointsFor) {}
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Roster(List<Entry> entries) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record Entry(long playerId, int lineupSlotId) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    private record EspnSchedule(List<ScheduleEntry> schedule) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ScheduleEntry(int matchupPeriodId, String playoffTierType, String winner, Side home, Side away) {}

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Side(int teamId, Double totalPoints) {
        double points() {
            return totalPoints == null ? 0 : totalPoints;
        }
    }
}
