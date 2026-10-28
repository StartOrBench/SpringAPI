package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.fantasy.events.LeagueEventRepository;
import com.example.StartOrBenchAPI.fantasy.events.LeagueEventType;
import com.example.StartOrBenchAPI.fantasy.rosters.FantasyRosterRepository;
import com.example.StartOrBenchAPI.fantasy.rosters.dto.RosterPlayerDto;
import com.example.StartOrBenchAPI.fantasy.ruleset.RulesetPresets;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.RosterPreset;
import com.example.StartOrBenchAPI.fantasy.ruleset.enums.ScoringPreset;
import com.example.StartOrBenchAPI.fantasy.season.dto.SeasonDto;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ScheduleServiceTest {

    @Mock private SeasonRepository seasonRepo;
    @Mock private FantasyRosterRepository rosterRepo;
    @Mock private LeagueEventRepository eventRepo;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private ScheduleService service;

    private static final Long LEAGUE = 7L;
    private static final UUID ACTOR = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        service = new ScheduleService(seasonRepo, rosterRepo, eventRepo, objectMapper);
    }

    private static JsonNode rules() {
        return new ObjectMapper().valueToTree(RulesetPresets.build(RosterPreset.STANDARD, ScoringPreset.FULL_PPR));
    }

    private SeasonLeague league(String provider, String status, Integer numWeeks) {
        return new SeasonLeague(LEAGUE, provider, status, 2026, 4, numWeeks, null, null, rules());
    }

    private List<UUID> teams(int n) {
        return IntStream.rangeClosed(1, n).mapToObj(i -> new UUID(0, i)).toList();
    }

    private void assertStatus(Throwable t, HttpStatus expected) {
        assertThat(t).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) t).getStatusCode()).isEqualTo(expected);
    }

    private RosterPlayerDto entry(int id, String position, boolean starter) {
        return new RosterPlayerDto(id, new UUID(0, 1), UUID.randomUUID(), null, starter, OffsetDateTime.now(),
                OffsetDateTime.now(), "N" + id, position, "KC");
    }

    private void stubReady(int teamCount, Integer numWeeks, int scoreboardRows, Integer firstUnstarted) {
        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(league("SOB", "DRAFT_COMPLETE", numWeeks)));
        when(seasonRepo.teamIds(LEAGUE)).thenReturn(teams(teamCount));
        when(seasonRepo.scoreboardRowCount(2026)).thenReturn(scoreboardRows);
        if (scoreboardRows > 0) {
            when(seasonRepo.firstUnstartedWeek(2026)).thenReturn(Optional.ofNullable(firstUnstarted));
        }
        org.mockito.Mockito.lenient().when(rosterRepo.findDetailedByTeamId(any())).thenReturn(List.of());
    }

    @Test
    void generate_writesTheSeasonStartsTheLineupsAndActivatesTheLeague() {
        stubReady(4, 14, 272, 5);

        SeasonDto result = service.generate(LEAGUE, ACTOR);

        assertThat(result).isEqualTo(new SeasonDto(LEAGUE, "IN_SEASON", 5, 14, 5));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Integer> weeks = ArgumentCaptor.forClass(Integer.class);
        verify(seasonRepo, org.mockito.Mockito.times(14)).insertWeek(eq(LEAGUE), eq(2026), weeks.capture(), any());
        assertThat(weeks.getAllValues()).containsExactlyElementsOf(IntStream.rangeClosed(5, 18).boxed().toList());
        teams(4).forEach(t -> verify(seasonRepo).snapshotLineup(t, 2026, 5));
        verify(seasonRepo).activate(LEAGUE, 14, 5);
        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.SCHEDULE_GENERATED), eq(ACTOR), eq(null), eq(false), any());
    }

    @Test
    void generate_capsTheSeasonAtNflWeek18() {
        stubReady(4, 14, 272, 12);

        SeasonDto result = service.generate(LEAGUE, ACTOR);

        assertThat(result.numWeeks()).isEqualTo(7);
        verify(seasonRepo, org.mockito.Mockito.times(7)).insertWeek(eq(LEAGUE), eq(2026), anyInt(), any());
        verify(seasonRepo).activate(LEAGUE, 7, 12);
    }

    @Test
    void generate_withoutALeagueSeasonLengthUsesTheDefault_andStartsAtWeek1WhenTheScoreboardIsNotLoaded() {
        stubReady(2, null, 0, null);

        SeasonDto result = service.generate(LEAGUE, ACTOR);

        assertThat(result.startWeek()).isEqualTo(1);
        assertThat(result.numWeeks()).isEqualTo(ScheduleService.DEFAULT_WEEKS);
    }

    @Test
    void generate_everyNflWeekAlreadyStarted_409AndNothingWritten() {
        stubReady(4, 14, 272, null);

        assertThatThrownBy(() -> service.generate(LEAGUE, ACTOR)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));

        verify(seasonRepo, never()).insertWeek(anyLong(), anyInt(), anyInt(), any());
        verify(seasonRepo, never()).activate(anyLong(), anyInt(), anyInt());
    }

    @Test
    void generate_seedsStartersOnlyForTeamsWithNoLineupYet() {
        stubReady(2, 14, 272, 1);
        UUID chosen = teams(2).get(0);
        when(rosterRepo.findDetailedByTeamId(chosen)).thenReturn(List.of(entry(1, "QB", true), entry(2, "RB", false)));
        UUID empty = teams(2).get(1);
        List<RosterPlayerDto> bench = new ArrayList<>(List.of(entry(10, "QB", false), entry(11, "RB", false), entry(12, "K", false)));
        when(rosterRepo.findDetailedByTeamId(empty)).thenReturn(bench);

        service.generate(LEAGUE, ACTOR);

        verify(rosterRepo, never()).setStarters(eq(chosen), any());
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Integer>> started = ArgumentCaptor.forClass(List.class);
        verify(rosterRepo).setStarters(eq(empty), started.capture());
        assertThat(started.getValue()).containsExactlyInAnyOrder(10, 11, 12);
    }

    @Test
    void generate_alreadyInSeason_isANoOp() {
        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(
                new SeasonLeague(LEAGUE, "SOB", "IN_SEASON", 2026, 4, 14, 5, 7, rules())));

        SeasonDto result = service.generate(LEAGUE, ACTOR);

        assertThat(result).isEqualTo(new SeasonDto(LEAGUE, "IN_SEASON", 5, 14, 7));
        verify(seasonRepo, never()).insertWeek(anyLong(), anyInt(), anyInt(), any());
        verify(seasonRepo, never()).activate(anyLong(), anyInt(), anyInt());
        verify(eventRepo, never()).record(any(), any(), any(), any(), anyBoolean(), any());
    }

    @Test
    void generate_draftNotComplete_409() {
        for (String status : new String[]{"PRE_DRAFT", "DRAFTING"}) {
            when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(league("SOB", status, 14)));

            assertThatThrownBy(() -> service.generate(LEAGUE, ACTOR)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        }
        verify(seasonRepo, never()).activate(anyLong(), anyInt(), anyInt());
    }

    @Test
    void generate_importedLeague_409_missingLeague_404_oddTeams_409() {
        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(league("sleeper", null, null)));
        assertThatThrownBy(() -> service.generate(LEAGUE, ACTOR)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));

        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.generate(LEAGUE, ACTOR)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));

        when(seasonRepo.lockLeague(LEAGUE)).thenReturn(Optional.of(league("SOB", "DRAFT_COMPLETE", 14)));
        when(seasonRepo.teamIds(LEAGUE)).thenReturn(teams(5));
        assertThatThrownBy(() -> service.generate(LEAGUE, ACTOR)).satisfies(t -> assertStatus(t, HttpStatus.CONFLICT));
        verify(seasonRepo, never()).insertWeek(anyLong(), anyInt(), anyInt(), any());
    }

    @Test
    void recordFailure_isACommissionerOnlyEvent() {
        service.recordFailure(LEAGUE, "boom");

        verify(eventRepo).record(eq(LEAGUE), eq(LeagueEventType.SCHEDULE_GENERATION_FAILED), eq(null), eq(null), eq(true), any());
    }
}
