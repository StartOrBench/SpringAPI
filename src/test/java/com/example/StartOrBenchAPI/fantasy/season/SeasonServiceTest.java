package com.example.StartOrBenchAPI.fantasy.season;

import com.example.StartOrBenchAPI.fantasy.season.dto.MatchupDto;
import com.example.StartOrBenchAPI.fantasy.season.dto.MatchupsDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;

@ExtendWith(MockitoExtension.class)
class SeasonServiceTest {

    @Mock private SeasonRepository seasonRepo;
    private SeasonService service;

    private static final Long LEAGUE = 7L;

    @BeforeEach
    void setUp() {
        service = new SeasonService(seasonRepo);
    }

    private SeasonLeague league(String provider, String status, Integer currentWeek) {
        return new SeasonLeague(LEAGUE, provider, status, 2026, 4, 14, 5, currentWeek, null);
    }

    private void assertStatus(Throwable t, HttpStatus expected) {
        assertThat(t).isInstanceOf(ResponseStatusException.class);
        assertThat(((ResponseStatusException) t).getStatusCode()).isEqualTo(expected);
    }

    @Test
    void matchups_defaultsToTheCurrentWeek() {
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(league("SOB", "IN_SEASON", 6)));
        when(seasonRepo.scheduleBounds(LEAGUE, 2026)).thenReturn(Optional.of(new int[]{5, 18}));
        List<MatchupDto> games = List.of();
        when(seasonRepo.findMatchups(LEAGUE, 2026, 6)).thenReturn(games);

        MatchupsDto result = service.matchups(LEAGUE, null);

        assertThat(result.week()).isEqualTo(6);
        assertThat(result.matchups()).isSameAs(games);
    }

    @Test
    void matchups_aRequestedWeekInsideTheScheduleIsUsed() {
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(league("SOB", "IN_SEASON", 6)));
        when(seasonRepo.scheduleBounds(LEAGUE, 2026)).thenReturn(Optional.of(new int[]{5, 18}));

        assertThat(service.matchups(LEAGUE, 18).week()).isEqualTo(18);
        verify(seasonRepo).findMatchups(LEAGUE, 2026, 18);
    }

    @Test
    void matchups_weekOutsideTheSchedule_400() {
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(league("SOB", "IN_SEASON", 6)));
        when(seasonRepo.scheduleBounds(LEAGUE, 2026)).thenReturn(Optional.of(new int[]{5, 18}));

        assertThatThrownBy(() -> service.matchups(LEAGUE, 4)).satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        assertThatThrownBy(() -> service.matchups(LEAGUE, 19)).satisfies(t -> assertStatus(t, HttpStatus.BAD_REQUEST));
        verify(seasonRepo, never()).findMatchups(anyLong(), anyInt(), anyInt());
    }

    @Test
    void matchups_beforeTheScheduleExists_isEmptyNotAnError() {
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(league("SOB", "DRAFTING", null)));
        when(seasonRepo.scheduleBounds(LEAGUE, 2026)).thenReturn(Optional.empty());

        MatchupsDto result = service.matchups(LEAGUE, null);

        assertThat(result.matchups()).isEmpty();
        assertThat(result.week()).isNull();
    }

    @Test
    void standings_importedLeague_404() {
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(league("sleeper", null, null)));

        assertThatThrownBy(() -> service.standings(LEAGUE)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void matchups_importedLeague_readsThePipelinesSchedule() {
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(league("sleeper", null, 8)));
        when(seasonRepo.scheduleBounds(LEAGUE, 2026)).thenReturn(Optional.of(new int[]{1, 14}));

        assertThat(service.matchups(LEAGUE, null).week()).isEqualTo(8);
        verify(seasonRepo).findMatchups(LEAGUE, 2026, 8);
    }

    @Test
    void matchups_missingLeague_404() {
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.matchups(LEAGUE, null)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void reads_missingLeague_404() {
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.standings(LEAGUE)).satisfies(t -> assertStatus(t, HttpStatus.NOT_FOUND));
    }

    @Test
    void standings_comesFromTheRepositoryAlreadyRanked() {
        when(seasonRepo.findLeague(LEAGUE)).thenReturn(Optional.of(league("SOB", "DRAFT_COMPLETE", null)));
        when(seasonRepo.findStandings(LEAGUE)).thenReturn(List.of());

        assertThat(service.standings(LEAGUE)).isEmpty();
        verify(seasonRepo).findStandings(LEAGUE);
    }
}
