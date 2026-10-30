package com.example.StartOrBenchAPI.fantasy.schedule;

import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleRepository.Pairing;
import com.example.StartOrBenchAPI.fantasy.schedule.ImportedScheduleRepository.WeekHome;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.FinalScoreDto;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.MatchupUpdateDto;
import com.example.StartOrBenchAPI.fantasy.schedule.dto.SchedulePairingDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ImportedScheduleServiceTest {

    @Mock private ImportedScheduleRepository repo;
    private ImportedScheduleService service;

    private static final Long LEAGUE = 665L;
    private static final long WEEK_8 = 100L;
    private static final UUID A = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID B = UUID.fromString("00000000-0000-0000-0000-00000000000b");
    private static final UUID C = UUID.fromString("00000000-0000-0000-0000-00000000000c");
    private static final UUID D = UUID.fromString("00000000-0000-0000-0000-00000000000d");

    @BeforeEach
    void setUp() {
        service = new ImportedScheduleService(repo);
    }

    private static SchedulePairingDto game(UUID home, UUID away) {
        return new SchedulePairingDto(LEAGUE, 2026, 8, home, away);
    }

    private void importedLeague() {
        when(repo.findProvider(LEAGUE)).thenReturn(Optional.of("sleeper"));
        when(repo.teamIds(LEAGUE)).thenReturn(Set.of(A, B, C, D));
    }

    @Test
    void replacePairings_newWeek_insertsEveryGame() {
        importedLeague();
        when(repo.upsertScheduleWeek(LEAGUE, 2026, 8)).thenReturn(WEEK_8);
        when(repo.findPairings(WEEK_8)).thenReturn(List.of());

        assertThat(service.replacePairings(List.of(game(A, B), game(C, D)))).isEqualTo(2);
        verify(repo).insertPairing(WEEK_8, A, B);
        verify(repo).insertPairing(WEEK_8, C, D);
    }

    @Test
    void replacePairings_sameGamesAgain_changesNothing() {
        importedLeague();
        when(repo.upsertScheduleWeek(LEAGUE, 2026, 8)).thenReturn(WEEK_8);
        when(repo.findPairings(WEEK_8)).thenReturn(List.of(new Pairing(1, A, B), new Pairing(2, C, D)));

        assertThat(service.replacePairings(List.of(game(A, B), game(C, D)))).isZero();
        verify(repo, never()).deleteMatchup(anyLong());
        verify(repo, never()).insertPairing(anyLong(), any(), any());
    }

    @Test
    void replacePairings_editedWeek_deletesStaleGamesBeforeInserting() {
        importedLeague();
        when(repo.upsertScheduleWeek(LEAGUE, 2026, 8)).thenReturn(WEEK_8);
        when(repo.findPairings(WEEK_8)).thenReturn(List.of(new Pairing(1, A, B), new Pairing(2, C, D)));

        assertThat(service.replacePairings(List.of(game(A, C), game(B, D)))).isEqualTo(2);
        InOrder order = inOrder(repo);
        order.verify(repo).deleteMatchup(1);
        order.verify(repo).deleteMatchup(2);
        order.verify(repo, times(2)).insertPairing(anyLong(), any(), any());
    }

    @Test
    void replacePairings_swappedHomeAndAway_isANewGame() {
        importedLeague();
        when(repo.upsertScheduleWeek(LEAGUE, 2026, 8)).thenReturn(WEEK_8);
        when(repo.findPairings(WEEK_8)).thenReturn(List.of(new Pairing(1, A, B)));

        assertThat(service.replacePairings(List.of(game(B, A)))).isEqualTo(1);
        verify(repo).deleteMatchup(1);
        verify(repo).insertPairing(WEEK_8, B, A);
    }

    @Test
    void replacePairings_byeKeepsANullAway() {
        importedLeague();
        when(repo.upsertScheduleWeek(LEAGUE, 2026, 8)).thenReturn(WEEK_8);
        when(repo.findPairings(WEEK_8)).thenReturn(List.of(new Pairing(1, A, null)));

        assertThat(service.replacePairings(List.of(game(A, null)))).isZero();
        verify(repo, never()).deleteMatchup(anyLong());
    }

    @Test
    void replacePairings_nativeLeague_rejectedBeforeAnyWrite() {
        when(repo.findProvider(LEAGUE)).thenReturn(Optional.of("SOB"));

        assertThatThrownBy(() -> service.replacePairings(List.of(game(A, B))))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repo, never()).upsertScheduleWeek(any(), anyInt(), anyInt());
    }

    @Test
    void replacePairings_unknownLeague_rejected() {
        when(repo.findProvider(LEAGUE)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.replacePairings(List.of(game(A, B))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void replacePairings_teamFromAnotherLeague_rejected() {
        importedLeague();
        UUID stranger = UUID.fromString("00000000-0000-0000-0000-0000000000ff");

        assertThatThrownBy(() -> service.replacePairings(List.of(game(A, stranger))))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repo, never()).upsertScheduleWeek(any(), anyInt(), anyInt());
    }

    @Test
    void replacePairings_teamTwiceInAWeek_rejected() {
        importedLeague();

        assertThatThrownBy(() -> service.replacePairings(List.of(game(A, B), game(C, A))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void replacePairings_teamPlayingItself_rejected() {
        importedLeague();

        assertThatThrownBy(() -> service.replacePairings(List.of(game(A, A))))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void updateMatchups_rowWithNothingToSet_rejected() {
        assertThatThrownBy(() -> service.updateMatchups(List.of(new MatchupUpdateDto(41L, null, null, null))))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repo, never()).updateMatchups(any());
    }

    @Test
    void updateMatchups_returnsTheRepositoryCount() {
        List<MatchupUpdateDto> rows = List.of(new MatchupUpdateDto(41L, new BigDecimal("88.4"), null, null));
        when(repo.updateMatchups(rows)).thenReturn(1);

        assertThat(service.updateMatchups(rows)).isEqualTo(1);
    }

    @Test
    void recordFinals_setsPointsAndTheResultOfStoredGames() {
        when(repo.findMatchupIds(LEAGUE, 2026)).thenReturn(Map.of(new WeekHome(1, A), 41L, new WeekHome(2, C), 42L,
                new WeekHome(3, A), 43L));
        when(repo.updateMatchups(any())).thenReturn(3);

        service.recordFinals(LEAGUE, 2026, List.of(
                new FinalScoreDto(1, A, new BigDecimal("120.5"), new BigDecimal("99")),
                new FinalScoreDto(2, C, new BigDecimal("101.2"), null),                    // bye: no result
                new FinalScoreDto(3, A, new BigDecimal("100"), new BigDecimal("100.00")),
                new FinalScoreDto(4, A, new BigDecimal("1"), new BigDecimal("2"))));       // not stored: skipped

        verify(repo).updateMatchups(List.of(
                new MatchupUpdateDto(41L, new BigDecimal("120.5"), new BigDecimal("99"), "H"),
                new MatchupUpdateDto(42L, new BigDecimal("101.2"), null, null),
                new MatchupUpdateDto(43L, new BigDecimal("100"), new BigDecimal("100.00"), "T")));
    }

    @Test
    void recordFinals_nothingStored_writesNothing() {
        when(repo.findMatchupIds(LEAGUE, 2026)).thenReturn(Map.of());

        assertThat(service.recordFinals(LEAGUE, 2026, List.of(
                new FinalScoreDto(1, A, new BigDecimal("1"), new BigDecimal("2"))))).isZero();
        verify(repo, never()).updateMatchups(any());
    }
}
