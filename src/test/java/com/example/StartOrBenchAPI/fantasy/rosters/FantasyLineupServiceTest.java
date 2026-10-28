package com.example.StartOrBenchAPI.fantasy.rosters;

import com.example.StartOrBenchAPI.fantasy.leagues.FantasyLeagueRepository;
import com.example.StartOrBenchAPI.fantasy.leagues.dto.FantasyLeagueDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.SetLineupDto;
import com.example.StartOrBenchAPI.fantasy.season.SeasonLeague;
import com.example.StartOrBenchAPI.fantasy.season.SeasonRepository;
import com.example.StartOrBenchAPI.fantasy.lock.LineupLockService;
import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.JoinPolicy;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.RosterPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.ScoringPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.Visibility;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.TeamInfoRepository;
import com.example.StartOrBenchAPI.fantasy.teamsinfo.dto.TeamInfoDto;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FantasyLineupServiceTest {

    @Mock private FantasyRosterRepository rosterRepo;
    @Mock private TeamInfoRepository teamInfoRepo;
    @Mock private FantasyLeagueRepository leagueRepo;
    @Mock private SeasonRepository seasonRepo;
    @Mock private LineupLockService lockService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private FantasyLineupService service;

    private static final UUID TEAM = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID USER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Long LEAGUE = 7L;
    private static final UUID QB1 = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID RB1 = UUID.fromString("00000000-0000-0000-0000-0000000000a2");
    private static final UUID WR1 = UUID.fromString("00000000-0000-0000-0000-0000000000a3");
    private static final UUID LB1 = UUID.fromString("00000000-0000-0000-0000-0000000000a4");
    private static final UUID STRANGER = UUID.fromString("00000000-0000-0000-0000-0000000000ff");
    private static final UUID DEF1 = UUID.fromString("00000000-0000-0000-0000-0000000000d1");
    private static final Timestamp NOW = Timestamp.from(Instant.now());

    // the real serialized shape of a preset ruleset — proves the stored JSON reads back into RosterConfig
    private static JsonNode rules(RosterPreset roster) {
        return new ObjectMapper().valueToTree(RulesetPresets.build(roster, ScoringPreset.FULL_PPR));
    }

    @BeforeEach
    void setUp() {
        service = new FantasyLineupService(rosterRepo, teamInfoRepo, leagueRepo, seasonRepo, lockService, objectMapper);
    }

    private FantasyLeagueDto league(String provider, JsonNode leagueRules) {
        return new FantasyLeagueDto(LEAGUE, null, provider, USER, 2026, "Test League", Visibility.PRIVATE,
                JoinPolicy.COMMISSIONER_INVITE, 15, 10, null, null, leagueRules, NOW, NOW);
    }

    private RosterPlayerDto player(int id, UUID playerId, String position) {
        return new RosterPlayerDto(id, TEAM, playerId, null, false, OffsetDateTime.now(), OffsetDateTime.now(),
                "Name " + id, position, "KC");
    }

    private RosterPlayerDto defense(int id, UUID defId) {
        return new RosterPlayerDto(id, TEAM, null, defId, false, OffsetDateTime.now(), OffsetDateTime.now(),
                "KC Defense", "DEF", "KC");
    }

    private void stubTeam(String provider, JsonNode leagueRules) {
        when(teamInfoRepo.findById(TEAM)).thenReturn(Optional.of(
                new TeamInfoDto(TEAM, USER, LEAGUE, BigDecimal.ZERO, 0, 0, "Team", "owner")));
        when(leagueRepo.findById(LEAGUE)).thenReturn(Optional.of(league(provider, leagueRules)));
    }

    private void assertStatus(Throwable t, HttpStatus expected) {
        assertThat(t).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) t).getStatusCode()).isEqualTo(expected);
    }

    // ---- setLineup ----

    @Test
    void setLineup_startsTheRequestedEntriesAndReturnsTheRoster() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(
                player(11, QB1, "QB"), player(12, RB1, "RB"), player(13, WR1, "WR"), defense(14, DEF1)));
        List<RosterPlayerDto> after = List.of(player(11, QB1, "QB"));
        when(rosterRepo.findDetailedByTeamId(TEAM)).thenReturn(after);

        List<RosterPlayerDto> result = service.setLineup(TEAM, new SetLineupDto(List.of(QB1, RB1), List.of(DEF1)));

        assertThat(result).isEqualTo(after);
        verify(rosterRepo).setStarters(TEAM, List.of(11, 12, 14));
    }

    private void stubSeason(String status, Integer currentWeek) {
        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(
                new SeasonLeague(LEAGUE, "SOB", status, 2026, 10, 14, 5, currentWeek, null)));
    }

    private static SeasonRepository.LineupRow row(UUID playerId, boolean starter) {
        return new SeasonRepository.LineupRow(playerId, null, starter);
    }

    private void stubWeek(int week, SeasonRepository.LineupRow... rows) {
        when(seasonRepo.weeklyLineup(TEAM, 2026, week)).thenReturn(List.of(rows));
    }

    private static LineupLockService.Locked none() {
        return new LineupLockService.Locked(java.util.Set.of(), java.util.Set.of());
    }

    private static LineupLockService.Locked lockedPlayers(UUID... ids) {
        return new LineupLockService.Locked(java.util.Set.of(ids), java.util.Set.of());
    }

    @Test
    void setLineup_benchingALockedStarter_409AndNothingChanges() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        stubSeason("IN_SEASON", 7);
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB"), player(12, RB1, "RB")));
        stubWeek(7, row(QB1, true), row(RB1, false));
        when(lockService.lockedAmong(2026, 7, List.of(QB1), List.of())).thenReturn(lockedPlayers(QB1));

        // an empty submission leaves the locked QB out: that is benching him
        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));

        verify(rosterRepo, never()).setStarters(any(), any());
        verify(seasonRepo, never()).snapshotLineup(any(), anyInt(), anyInt());
    }

    @Test
    void setLineup_startingALockedBenchPlayer_409() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        stubSeason("IN_SEASON", 7);
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB"), player(12, RB1, "RB")));
        stubWeek(7, row(QB1, true), row(RB1, false));
        when(lockService.lockedAmong(2026, 7, List.of(RB1), List.of())).thenReturn(lockedPlayers(RB1));

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(QB1, RB1), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));

        verify(rosterRepo, never()).setStarters(any(), any());
    }

    @Test
    void setLineup_changesAmongUnlockedPlayers_succeed_andLockedUnchangedStartersAreFine() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        stubSeason("IN_SEASON", 7);
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(
                player(11, QB1, "QB"), player(12, RB1, "RB"), player(13, WR1, "WR")));
        // QB (locked, already starting) stays; RB comes out, WR goes in: only RB and WR are checked
        stubWeek(7, row(QB1, true), row(RB1, true), row(WR1, false));
        when(lockService.lockedAmong(any(Integer.class), any(Integer.class), any(), any())).thenReturn(none());

        service.setLineup(TEAM, new SetLineupDto(List.of(QB1, WR1), List.of()));

        verify(lockService).lockedAmong(org.mockito.ArgumentMatchers.eq(2026), org.mockito.ArgumentMatchers.eq(7),
                org.mockito.ArgumentMatchers.argThat(ids -> ids.size() == 2 && ids.contains(RB1) && ids.contains(WR1)),
                org.mockito.ArgumentMatchers.eq(List.of()));
        verify(rosterRepo).setStarters(TEAM, List.of(11, 13));
    }

    @Test
    void setLineup_noWeeklyLineupForTheCurrentWeek_409() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        stubSeason("IN_SEASON", 7);
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB")));
        stubWeek(7);

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(QB1), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(rosterRepo, never()).setStarters(any(), any());
    }

    @Test
    void setLineup_importedLeague_isNeverLockedOrChecked() {
        stubTeam("sleeper", rules(RosterPreset.STANDARD));

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(QB1), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verifyNoInteractions(lockService);
        verify(seasonRepo, never()).lockLeague(any());
    }

    @Test
    void setLineup_inSeason_rewritesTheCurrentWeeksLineupToo() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        stubSeason("IN_SEASON", 7);
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB")));
        stubWeek(7, row(QB1, false));
        when(lockService.lockedAmong(2026, 7, List.of(QB1), List.of())).thenReturn(none());

        service.setLineup(TEAM, new SetLineupDto(List.of(QB1), List.of()));

        verify(rosterRepo).setStarters(TEAM, List.of(11));
        verify(seasonRepo).snapshotLineup(TEAM, 2026, 7);
    }

    @Test
    void setLineup_beforeTheSeason_onlyTheStarterFlagsChange() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        stubSeason("DRAFT_COMPLETE", null);
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB")));

        service.setLineup(TEAM, new SetLineupDto(List.of(QB1), List.of()));

        verify(rosterRepo).setStarters(TEAM, List.of(11));
        verify(seasonRepo, never()).snapshotLineup(any(), anyInt(), anyInt());
    }

    @Test
    void setLineup_invalidLineup_changesNothing() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB")));

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(STRANGER), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));

        verify(seasonRepo, never()).snapshotLineup(any(), anyInt(), anyInt());
    }

    @Test
    void setLineup_emptyOrOmittedLists_benchesEveryone() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB")));

        service.setLineup(TEAM, new SetLineupDto(null, null));

        verify(rosterRepo).setStarters(TEAM, List.of());
    }

    @Test
    void setLineup_noSuchTeam_404() {
        when(teamInfoRepo.findById(TEAM)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void setLineup_importedLeague_409AndNothingLocked() {
        stubTeam("sleeper", rules(RosterPreset.STANDARD));

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(QB1), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(rosterRepo, never()).lockRosterForLineup(any());
        verify(rosterRepo, never()).setStarters(any(), any());
    }

    @Test
    void setLineup_playerNotOnThisRoster_400() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB")));

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(STRANGER), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        verify(rosterRepo, never()).setStarters(any(), any());
    }

    @Test
    void setLineup_defenseNotOnThisRoster_400() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB")));

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(), List.of(DEF1))))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void setLineup_samePlayerListedTwice_400BeforeTouchingTheRoster() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(QB1, QB1), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        verify(rosterRepo, never()).lockRosterForLineup(any());
    }

    @Test
    void setLineup_tooManyAtAPosition_400AndNothingSaved() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        UUID qb2 = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB"), player(12, qb2, "QB")));

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(QB1, qb2), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        verify(rosterRepo, never()).setStarters(any(), any());
    }

    @Test
    void setLineup_superflexLeagueAllowsASecondQb() {
        stubTeam("SOB", rules(RosterPreset.SUPERFLEX));
        UUID qb2 = UUID.fromString("00000000-0000-0000-0000-0000000000b1");
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, QB1, "QB"), player(12, qb2, "QB")));

        service.setLineup(TEAM, new SetLineupDto(List.of(QB1, qb2), List.of()));

        verify(rosterRepo).setStarters(TEAM, List.of(11, 12));
    }

    @Test
    void setLineup_positionThatCantStart_400() {
        stubTeam("SOB", rules(RosterPreset.STANDARD));
        when(rosterRepo.lockRosterForLineup(TEAM)).thenReturn(List.of(player(11, LB1, "LB")));

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(LB1), List.of())))
                .satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
    }

    @Test
    void setLineup_leagueWithoutReadableRules_isAServerErrorNotAClientOne() {
        stubTeam("SOB", null);

        assertThatThrownBy(() -> service.setLineup(TEAM, new SetLineupDto(List.of(), List.of())))
                .isInstanceOf(IllegalStateException.class);
    }

    // ---- slot-fitting rules ----

    private static final RosterConfig STANDARD = RulesetPresets.build(RosterPreset.STANDARD, ScoringPreset.FULL_PPR).roster();
    private static final RosterConfig SUPERFLEX = RulesetPresets.build(RosterPreset.SUPERFLEX, ScoringPreset.FULL_PPR).roster();

    private static List<String> lineup(String... positions) {
        return List.of(positions);
    }

    private static void ok(RosterConfig slots, String... positions) {
        FantasyLineupService.validateLineup(slots, lineup(positions));
    }

    private static void rejected(RosterConfig slots, String... positions) {
        assertThatThrownBy(() -> FantasyLineupService.validateLineup(slots, lineup(positions)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void validateLineup_presetsAreWhatTheseTestsAssume() {
        // 1 QB, 2 RB, 2 WR, 1 TE, 1 FLEX, 0/1 SUPERFLEX, 1 K, 1 DEF
        assertThat(STANDARD.qb()).isEqualTo(1);
        assertThat(STANDARD.rb()).isEqualTo(2);
        assertThat(STANDARD.wr()).isEqualTo(2);
        assertThat(STANDARD.te()).isEqualTo(1);
        assertThat(STANDARD.flex()).isEqualTo(1);
        assertThat(STANDARD.superflex()).isZero();
        assertThat(SUPERFLEX.superflex()).isEqualTo(1);
        assertThat(STANDARD.k()).isEqualTo(1);
        assertThat(STANDARD.def()).isEqualTo(1);
    }

    @Test
    void validateLineup_fullStandardLineup_ok() {
        ok(STANDARD, "QB", "RB", "RB", "WR", "WR", "TE", "RB", "K", "DEF");
    }

    @Test
    void validateLineup_emptyAndPartialLineups_ok() {
        ok(STANDARD);
        ok(STANDARD, "QB", "WR");
    }

    @Test
    void validateLineup_flexTakesWhateverSkillPlayerOverflows() {
        ok(STANDARD, "QB", "RB", "RB", "WR", "WR", "TE", "WR", "K", "DEF"); // WR in flex
        ok(STANDARD, "QB", "RB", "RB", "WR", "WR", "TE", "TE", "K", "DEF"); // second TE in flex
    }

    @Test
    void validateLineup_standardRejectsSecondQbAndSecondKickerAndDefense() {
        rejected(STANDARD, "QB", "QB");
        rejected(STANDARD, "K", "K");
        rejected(STANDARD, "DEF", "DEF");
    }

    @Test
    void validateLineup_standardOnlyOneFlex() {
        rejected(STANDARD, "RB", "RB", "RB", "RB");           // 2 over, 1 flex
        rejected(STANDARD, "RB", "RB", "RB", "WR", "WR", "WR"); // RB and WR both overflow, 1 flex
    }

    @Test
    void validateLineup_superflexTakesASecondQb() {
        ok(SUPERFLEX, "QB", "QB");
        rejected(SUPERFLEX, "QB", "QB", "QB");
    }

    @Test
    void validateLineup_superflexSlotIsSharedBetweenQbOverflowAndSkillOverflow() {
        ok(SUPERFLEX, "QB", "QB", "RB", "RB", "RB");            // QB takes superflex, RB takes flex
        rejected(SUPERFLEX, "QB", "QB", "RB", "RB", "RB", "RB"); // superflex gone, 2 RB over for 1 flex
    }

    @Test
    void validateLineup_superflexHelpsSkillPlayersWhenNoSecondQb() {
        ok(SUPERFLEX, "QB", "RB", "RB", "RB", "WR", "WR", "WR"); // flex + superflex take the extra RB and WR
        rejected(SUPERFLEX, "RB", "RB", "RB", "RB", "RB");       // 3 over, only flex + superflex
    }

    @Test
    void validateLineup_onlyLineupPositionsCanStart() {
        rejected(STANDARD, "LB");
        rejected(STANDARD, "P");
        rejected(STANDARD, "QB", "OL");
    }
}
