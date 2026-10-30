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
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class EspnClientTest {

    private static final String LEAGUE_URL = "https://lm-api-reads.fantasy.espn.com/apis/v3/games/ffl/seasons/2026"
            + "/segments/0/leagues/123456?view=mTeam&view=mRoster&view=mSettings&view=mStatus";
    private static final String SWID = "{aaaaaaaa-1111-2222-3333-444444444444}";
    private static final String NORMALIZED_SWID = "AAAAAAAA-1111-2222-3333-444444444444";

    private MockRestServiceServer server;
    private EspnClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new EspnClient(builder);
    }

    private static ImportRequestDto request(Long leagueId, String swid, String espnS2) {
        return new ImportRequestDto("espn", null, leagueId, swid, espnS2);
    }

    private ImportedAccountDto fetchFixture() throws IOException {
        String body = new ClassPathResource("thirdparty/espn/league.json").getContentAsString(StandardCharsets.UTF_8);
        server.expect(requestTo(LEAGUE_URL))
                .andExpect(header(HttpHeaders.COOKIE, "SWID={" + NORMALIZED_SWID + "}; espn_s2=s2cookie"))
                .andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        return client.fetchAccount(request(123456L, SWID, "s2cookie"), 2026);
    }

    private static ImportedTeamDto team(ImportedLeagueDto league, int providerTeamId) {
        return league.teams().stream()
                .filter(t -> t.providerTeamId() == providerTeamId)
                .findFirst().orElseThrow();
    }

    @Test
    void providerName_isLowercaseEspn() {
        assertThat(client.providerName()).isEqualTo("espn");
    }

    @Test
    void fetchAccount_requestsTheLeagueWithCookies_andReturnsIt() throws IOException {
        ImportedAccountDto account = fetchFixture();

        server.verify();
        assertThat(account.providerUserId()).isEqualTo(NORMALIZED_SWID);
        assertThat(account.leagues()).hasSize(1);
    }

    @Test
    void fetchAccount_mapsLeagueFields() throws IOException {
        ImportedLeagueDto league = fetchFixture().leagues().getFirst();

        assertThat(league.externalId()).isEqualTo(123456L);
        assertThat(league.leagueName()).isEqualTo("Test League");
        assertThat(league.season()).isEqualTo(2026);
        // sum of lineupSlotCounts: starters + bench + IR
        assertThat(league.rosterSize()).isEqualTo(17);
        assertThat(league.numTeams()).isEqualTo(3);
        assertThat(league.currentWeek()).isEqualTo(4);
        assertThat(league.draftId()).isZero();
        // QB, 2 RB, 2 WR, TE, FLEX (23), D/ST (16), K; bench is 7 BE + 1 IR
        assertThat(league.roster()).isEqualTo(new RosterConfig(1, 2, 2, 1, 1, 0, 1, 1, 17, 8));
    }

    @Test
    void fetchAccount_countsFlexVariantsAndOp_andDropsIdpSlots() {
        // RB/WR (3), WR/TE (5), OP (7), DL (11), LB (10), P (18), HC (19), BE (20)
        server.expect(requestTo(LEAGUE_URL)).andRespond(withSuccess("""
                {"settings":{"name":"IDP","rosterSettings":{"lineupSlotCounts":
                  {"0":1,"3":1,"5":1,"7":1,"11":2,"10":1,"18":1,"19":1,"20":5}}},
                 "members":[],"teams":[]}""", MediaType.APPLICATION_JSON));

        ImportedLeagueDto league = client.fetchAccount(request(123456L, SWID, "s2cookie"), 2026).leagues().getFirst();

        assertThat(league.roster()).isEqualTo(new RosterConfig(1, 0, 0, 0, 2, 1, 0, 0, 14, 5));
    }

    @Test
    void fetchAccount_mapsTeamsAndNormalizesOwnerIds() throws IOException {
        ImportedLeagueDto league = fetchFixture().leagues().getFirst();

        ImportedTeamDto mine = team(league, 1);
        assertThat(mine.providerUserId()).isEqualTo(NORMALIZED_SWID);
        assertThat(mine.teamName()).isEqualTo("My Team");
        assertThat(mine.ownerName()).isEqualTo("me");
        assertThat(mine.wins()).isEqualTo(1);
        assertThat(mine.losses()).isEqualTo(2);
        assertThat(mine.totPoints()).isEqualByComparingTo("401.34");

        ImportedTeamDto rival = team(league, 2);
        assertThat(rival.providerUserId()).isEqualTo("BBBBBBBB-5555-6666-7777-888888888888");
        assertThat(rival.ownerName()).isEqualTo("rival");
        // older leagues have location + nickname instead of name
        assertThat(rival.teamName()).isEqualTo("Rival Squad");
    }

    @Test
    void fetchAccount_skipsOwnerlessTeams() throws IOException {
        ImportedLeagueDto league = fetchFixture().leagues().getFirst();

        assertThat(league.teams()).extracting(ImportedTeamDto::providerTeamId).containsExactly(1, 2);
    }

    @Test
    void fetchAccount_benchAndIrAreNotStarters_andDefensesBecomeAbbreviations() throws IOException {
        ImportedLeagueDto league = fetchFixture().leagues().getFirst();

        assertThat(team(league, 1).roster()).containsExactly(
                new ImportedRosterPlayerDto("4430807", true),
                new ImportedRosterPlayerDto("3929630", false),
                new ImportedRosterPlayerDto("4361370", false),
                new ImportedRosterPlayerDto("DEN", true));
        // ESPN's WSH is WAS in nfl_team_info
        assertThat(team(league, 2).roster()).containsExactly(
                new ImportedRosterPlayerDto("WAS", false),
                new ImportedRosterPlayerDto("HOU", true));
    }

    @Test
    void fetchAccount_swidWithoutBraces_isSentWithBraces() throws IOException {
        server.expect(requestTo(LEAGUE_URL))
                .andExpect(header(HttpHeaders.COOKIE, "SWID={" + NORMALIZED_SWID + "}; espn_s2=s2cookie"))
                .andRespond(withSuccess("{\"id\":123456,\"settings\":{\"name\":\"x\"},\"teams\":[],\"members\":[]}",
                        MediaType.APPLICATION_JSON));

        ImportedAccountDto account = client.fetchAccount(request(123456L, " " + NORMALIZED_SWID.toLowerCase() + " ", "s2cookie"), 2026);

        server.verify();
        assertThat(account.providerUserId()).isEqualTo(NORMALIZED_SWID);
    }

    @Test
    void normalizeSwid_stripsBracesAndUppercases() {
        assertThat(EspnClient.normalizeSwid("{abc-def}")).isEqualTo("ABC-DEF");
        assertThat(EspnClient.normalizeSwid(" ABC-DEF ")).isEqualTo("ABC-DEF");
    }

    @Test
    void fetchAccount_unauthorized_throwsAuthException() {
        // ESPN answers both bad cookies and leagues the user can't see with 401
        server.expect(requestTo(LEAGUE_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> client.fetchAccount(request(123456L, SWID, "s2cookie"), 2026))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
    }

    @Test
    void fetchAccount_notFound_throwsNotFound() {
        server.expect(requestTo(LEAGUE_URL)).andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThatThrownBy(() -> client.fetchAccount(request(123456L, SWID, "s2cookie"), 2026))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND));
    }

    @Test
    void fetchAccount_espnDown_throwsUnavailable() {
        server.expect(requestTo(LEAGUE_URL)).andRespond(withStatus(HttpStatus.BAD_GATEWAY));

        assertThatThrownBy(() -> client.fetchAccount(request(123456L, SWID, "s2cookie"), 2026))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_GATEWAY));
    }

    @Test
    void fetchAccount_missingFields_throwsIllegalArgument() {
        assertThatThrownBy(() -> client.fetchAccount(request(null, SWID, "s2cookie"), 2026))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.fetchAccount(request(123456L, " ", "s2cookie"), 2026))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> client.fetchAccount(request(123456L, SWID, null), 2026))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // ---- fetchSchedule ----

    @Test
    void fetchSchedule_keepsRegularSeasonGamesWithEspnsHomeAndAway() {
        server.expect(requestTo("https://lm-api-reads.fantasy.espn.com/apis/v3/games/ffl/seasons/2026"
                        + "/segments/0/leagues/123456?view=mMatchupScore"))
                .andExpect(header(HttpHeaders.COOKIE, "SWID={" + NORMALIZED_SWID + "}; espn_s2=s2cookie"))
                .andRespond(withSuccess("""
                        {"schedule":[
                          {"matchupPeriodId":1,"playoffTierType":"NONE","winner":"HOME",
                           "home":{"teamId":2,"totalPoints":140.96},"away":{"teamId":3,"totalPoints":130.32}},
                          {"matchupPeriodId":2,"playoffTierType":"NONE","winner":"UNDECIDED",
                           "home":{"teamId":4,"totalPoints":0.0}},
                          {"matchupPeriodId":15,"playoffTierType":"WINNERS_BRACKET","home":{"teamId":1},"away":{"teamId":2}}
                        ]}""", MediaType.APPLICATION_JSON));
        ImportedLeagueDto league = new ImportedLeagueDto(123456L, "L", 2026, 15, 4, 8, 0L, null, List.of());

        List<ImportedGameDto> games = client.fetchSchedule(request(123456L, SWID, "s2cookie"), league);

        assertThat(games).containsExactly(new ImportedGameDto(1, 2, 3, 140.96, 130.32, true),
                new ImportedGameDto(2, 4, null, 0, null, false));
    }
}
