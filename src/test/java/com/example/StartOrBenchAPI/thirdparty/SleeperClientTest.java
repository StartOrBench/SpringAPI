package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportRequestDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedAccountDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedGameDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedRosterPlayerDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedTeamDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class SleeperClientTest {

    private static final String BASE = "https://api.sleeper.app/v1";
    private static final String USER_ID = "996141837163364352";   // zang173
    private static final String DOJA = "1319076337654202368";
    private static final String DYNASTY = "1389319512200847360";

    private MockRestServiceServer server;
    private SleeperClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new SleeperClient(builder);
    }

    private static String fixture(String name) throws IOException {
        return new ClassPathResource("thirdparty/sleeper/" + name).getContentAsString(StandardCharsets.UTF_8);
    }

    private void respond(String url, String body) {
        server.expect(requestTo(url)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
    }

    private void respondWithLeague(String leagueId) throws IOException {
        respond(BASE + "/league/" + leagueId + "/rosters", fixture("league_" + leagueId + "_rosters.json"));
        respond(BASE + "/league/" + leagueId + "/users", fixture("league_" + leagueId + "_users.json"));
    }

    private static ImportRequestDto request(String username) {
        return new ImportRequestDto("sleeper", username, null, null, null);
    }

    private ImportedAccountDto fetchBothLeagues() throws IOException {
        respond(BASE + "/user/zang173", fixture("user.json"));
        respond(BASE + "/user/" + USER_ID + "/leagues/nfl/2026", fixture("user_leagues.json"));
        respondWithLeague(DYNASTY);
        respondWithLeague(DOJA);
        return client.fetchAccount(request("zang173"), 2026);
    }

    private static ImportedLeagueDto league(ImportedAccountDto account, String leagueId) {
        return account.leagues().stream()
                .filter(l -> l.externalId() == Long.parseLong(leagueId))
                .findFirst().orElseThrow();
    }

    private static ImportedTeamDto team(ImportedLeagueDto league, int providerTeamId) {
        return league.teams().stream()
                .filter(t -> t.providerTeamId() == providerTeamId)
                .findFirst().orElseThrow();
    }

    @Test
    void providerName_isLowercaseSleeper() {
        assertThat(client.providerName()).isEqualTo("sleeper");
    }

    @Test
    void fetchAccount_returnsEveryLeagueForTheSeason() throws IOException {
        ImportedAccountDto account = fetchBothLeagues();

        server.verify();
        assertThat(account.providerUserId()).isEqualTo(USER_ID);
        assertThat(account.leagues()).extracting(ImportedLeagueDto::externalId)
                .containsExactly(Long.parseLong(DYNASTY), Long.parseLong(DOJA));
    }

    @Test
    void fetchAccount_mapsLeagueFields() throws IOException {
        ImportedLeagueDto doja = league(fetchBothLeagues(), DOJA);

        assertThat(doja.leagueName()).isEqualTo("Doja cat so sexy");
        assertThat(doja.season()).isEqualTo(2026);
        // 20 roster_positions + 1 reserve (IR) slot + 3 taxi slots
        assertThat(doja.rosterSize()).isEqualTo(24);
        assertThat(doja.numTeams()).isEqualTo(10);
        assertThat(doja.draftId()).isEqualTo(1319076337662570496L);
        assertThat(doja.teams()).hasSize(10);
    }

    @Test
    void fetchAccount_countsRosterPositionsIntoSlots() throws IOException {
        ImportedAccountDto account = fetchBothLeagues();

        // QB RB RB WR WR TE FLEX FLEX K DEF + 10 BN; bench also takes 1 reserve (IR) and 3 taxi slots
        assertThat(league(account, DOJA).roster()).isEqualTo(new RosterConfig(1, 2, 2, 1, 2, 0, 1, 1, 24, 14));
        // three FLEX and a SUPER_FLEX, no K or DEF; 12 BN + 2 reserve + 3 taxi
        assertThat(league(account, DYNASTY).roster()).isEqualTo(new RosterConfig(1, 2, 2, 1, 3, 1, 0, 0, 27, 17));
    }

    @Test
    void fetchAccount_countsFlexVariantsAsFlex_andDropsIdpSlots() {
        respond(BASE + "/user/zang173", "{\"user_id\":\"" + USER_ID + "\"}");
        respond(BASE + "/user/" + USER_ID + "/leagues/nfl/2026", """
                [{"league_id":"42","name":"IDP","season":"2026","total_rosters":2,"draft_id":"7",
                  "roster_positions":["QB","WRRB_FLEX","REC_FLEX","DL","LB","DB","IDP_FLEX","BN"]}]""");
        respond(BASE + "/league/42/rosters", "[]");
        respond(BASE + "/league/42/users", "[]");

        ImportedLeagueDto idp = client.fetchAccount(request("zang173"), 2026).leagues().getFirst();

        assertThat(idp.roster()).isEqualTo(new RosterConfig(1, 0, 0, 0, 2, 0, 0, 0, 8, 1));
    }

    @Test
    void fetchAccount_mapsTeamFields() throws IOException {
        ImportedTeamDto zang = team(league(fetchBothLeagues(), DOJA), 3);

        assertThat(zang.providerUserId()).isEqualTo(USER_ID);
        assertThat(zang.teamName()).isEqualTo("RB University");
        assertThat(zang.ownerName()).isEqualTo("zang173");
        assertThat(zang.wins()).isZero();
        assertThat(zang.losses()).isZero();
        assertThat(zang.totPoints()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    @Test
    void fetchAccount_teamWithoutTeamName_fallsBackToDisplayName() throws IOException {
        // zang173 has no metadata.team_name in the dynasty league
        ImportedTeamDto zang = team(league(fetchBothLeagues(), DYNASTY), 10);

        assertThat(zang.teamName()).isEqualTo("Team zang173");
        assertThat(zang.totPoints()).isEqualByComparingTo("258");
    }

    @Test
    void fetchAccount_mapsRosterWithStartersAndDefenses() throws IOException {
        ImportedTeamDto domburns = team(league(fetchBothLeagues(), DOJA), 1);

        assertThat(domburns.roster()).hasSize(23);
        assertThat(domburns.roster()).filteredOn(ImportedRosterPlayerDto::isStarter).hasSize(10);
        // Sleeper lists defenses by team abbreviation; they're resolved against nfl_defenses later
        assertThat(domburns.roster()).extracting(ImportedRosterPlayerDto::providerPlayerId).contains("JAX", "11624");
    }

    @Test
    void fetchAccount_skipsOwnerlessTeamsAndUsesLegAsCurrentWeek() {
        respond(BASE + "/user/zang173", "{\"user_id\":\"" + USER_ID + "\"}");
        respond(BASE + "/user/" + USER_ID + "/leagues/nfl/2026", """
                [{"league_id":"42","name":"Edge","season":"2026","total_rosters":3,"draft_id":"7",
                  "roster_positions":["QB","RB","BN"],"settings":{"reserve_slots":0,"taxi_slots":0,"leg":5}}]""");
        respond(BASE + "/league/42/rosters", """
                [{"roster_id":1,"owner_id":"%s","players":["4046","DAL"],"starters":["4046"],
                  "settings":{"wins":2,"losses":1,"fpts":301}},
                 {"roster_id":2,"owner_id":null,"players":["1234"],"starters":[],
                  "settings":{"wins":0,"losses":3,"fpts":150}},
                 {"roster_id":3,"owner_id":"555","players":null,"starters":null,
                  "settings":{"wins":1,"losses":2,"fpts":200}}]""".formatted(USER_ID));
        respond(BASE + "/league/42/users", """
                [{"user_id":"%s","display_name":"zang173","metadata":{"team_name":"RB University"}},
                 {"user_id":"555","display_name":"other","metadata":null}]""".formatted(USER_ID));

        ImportedLeagueDto edge = client.fetchAccount(request("zang173"), 2026).leagues().getFirst();

        assertThat(edge.currentWeek()).isEqualTo(5);
        assertThat(edge.rosterSize()).isEqualTo(3);
        assertThat(edge.roster()).isEqualTo(new RosterConfig(1, 1, 0, 0, 0, 0, 0, 0, 3, 1));
        assertThat(edge.teams()).extracting(ImportedTeamDto::providerTeamId).containsExactly(1, 3);
        assertThat(team(edge, 1).roster()).containsExactly(
                new ImportedRosterPlayerDto("4046", true),
                new ImportedRosterPlayerDto("DAL", false));
        assertThat(team(edge, 3).teamName()).isEqualTo("Team other");
        assertThat(team(edge, 3).roster()).isEmpty();
    }

    @Test
    void fetchAccount_unknownUsername_throwsNotFound() {
        // Sleeper answers an unknown username with 200 and a literal null body
        respond(BASE + "/user/nobody", "null");

        assertThatThrownBy(() -> client.fetchAccount(request("nobody"), 2026))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void fetchAccount_blankUsername_throwsIllegalArgument() {
        assertThatThrownBy(() -> client.fetchAccount(request(" "), 2026))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void fetchAccount_oneLeagueFails_skipsItAndKeepsTheOthers() throws IOException {
        respond(BASE + "/user/zang173", fixture("user.json"));
        respond(BASE + "/user/" + USER_ID + "/leagues/nfl/2026", fixture("user_leagues.json"));
        server.expect(requestTo(BASE + "/league/" + DYNASTY + "/rosters"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));
        respondWithLeague(DOJA);

        ImportedAccountDto account = client.fetchAccount(request("zang173"), 2026);

        server.verify();
        assertThat(account.leagues()).extracting(ImportedLeagueDto::externalId)
                .containsExactly(Long.parseLong(DOJA));
    }

    @Test
    void fetchAccount_sleeperDown_throwsUnavailable() {
        server.expect(requestTo(BASE + "/user/zang173"))
                .andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));

        assertThatThrownBy(() -> client.fetchAccount(request("zang173"), 2026))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    // ---- fetchSchedule ----

    private static ImportedLeagueDto dynasty() {
        return new ImportedLeagueDto(Long.parseLong(DYNASTY), "Dynasty", 2026, 15, 4, 8, null, null, List.of());
    }

    @Test
    void fetchSchedule_readsTheRegularSeasonWeeksAndPairsByMatchupId() {
        respond(BASE + "/league/" + DYNASTY, """
                {"league_id":"%s","settings":{"start_week":1,"playoff_week_start":3,"last_scored_leg":1}}"""
                .formatted(DYNASTY));
        respond(BASE + "/league/" + DYNASTY + "/matchups/1", """
                [{"roster_id":4,"matchup_id":1,"points":90.2},{"roster_id":2,"matchup_id":2,"points":101.0},
                 {"roster_id":1,"matchup_id":1,"points":110.4},{"roster_id":3,"matchup_id":2,"points":99.9}]""");
        respond(BASE + "/league/" + DYNASTY + "/matchups/2", """
                [{"roster_id":1,"matchup_id":1,"points":12.5},{"roster_id":2,"matchup_id":null},
                 {"roster_id":3,"matchup_id":2}]""");

        List<ImportedGameDto> games = client.fetchSchedule(request("zang173"), dynasty());

        // week 1 is scored (final); week 2: roster 2 has no game, roster 3 is alone under matchup 2 (a bye);
        // no request for playoff week 3
        assertThat(games).containsExactly(
                new ImportedGameDto(1, 1, 4, 110.4, 90.2, true), new ImportedGameDto(1, 2, 3, 101.0, 99.9, true),
                new ImportedGameDto(2, 1, null, 12.5, null, false), new ImportedGameDto(2, 3, null, 0, null, false));
        server.verify();
    }

    @Test
    void fetchSchedule_noPlayoffWeekMeansThroughWeek18() {
        respond(BASE + "/league/" + DYNASTY, """
                {"league_id":"%s","settings":{"start_week":17,"playoff_week_start":0}}""".formatted(DYNASTY));
        respond(BASE + "/league/" + DYNASTY + "/matchups/17", "[]");
        respond(BASE + "/league/" + DYNASTY + "/matchups/18", "[]");

        assertThat(client.fetchSchedule(request("zang173"), dynasty())).isEmpty();
        server.verify();
    }
}
