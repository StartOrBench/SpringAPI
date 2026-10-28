package com.example.StartOrBenchAPI.fantasy.lock;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LineupLockServiceTest {

    @Mock private LineupLockRepository repo;
    private static final OffsetDateTime AT = OffsetDateTime.parse("2026-10-04T17:00:00Z");
    private LineupLockService service;

    private static final UUID KC_QB = new UUID(0, 1);
    private static final UUID DEN_WR = new UUID(0, 2);
    private static final UUID KC_DEF = new UUID(0, 3);

    @BeforeEach
    void setUp() {
        service = new LineupLockService(repo, () -> AT);
    }

    private void assets() {
        when(repo.assetTeams(any(), any())).thenReturn(List.of(
                new LineupLockRepository.AssetTeam(KC_QB, null, "KC"),
                new LineupLockRepository.AssetTeam(DEN_WR, null, "DEN"),
                new LineupLockRepository.AssetTeam(null, KC_DEF, "KC")));
    }

    @Test
    void locksOnlyTheAssetsWhoseTeamsGameHasStarted_players_and_defenses() {
        assets();
        when(repo.teamStates(eq(2026), eq(5), any(), eq(AT))).thenReturn(Map.of(
                "KC", new TeamGameState(true, true, true, 11),      // Thursday game, started
                "DEN", new TeamGameState(true, false, true, 14)));  // Sunday game, not yet

        LineupLockService.Locked locked = service.lockedAmong(2026, 5, List.of(KC_QB, DEN_WR), List.of(KC_DEF));

        assertThat(locked.players()).containsExactly(KC_QB);
        assertThat(locked.defs()).containsExactly(KC_DEF);
    }

    @Test
    void usesTheInjectedClockForTheScoreboardQuery() {
        assets();
        when(repo.teamStates(eq(2026), eq(5), any(), eq(AT))).thenReturn(Map.of());

        service.lockedAmong(2026, 5, List.of(KC_QB), List.of());

        verify(repo).teamStates(eq(2026), eq(5), eq(Set.of("KC", "DEN")), eq(AT));
    }

    @Test
    void nothingToCheckMeansNoQueries() {
        assertThat(service.lockedAmong(2026, 5, List.of(), List.of()).isEmpty()).isTrue();
        verifyNoInteractions(repo);
    }

    @Test
    void aTeamTheScoreboardDoesNotKnowIsLeftAlone() {
        assets();
        when(repo.teamStates(eq(2026), eq(5), any(), eq(AT))).thenReturn(Map.of());

        assertThat(service.lockedAmong(2026, 5, List.of(KC_QB), List.of()).isEmpty()).isTrue();
    }

    @Test
    void aMissingGameRowAfterTheWeekBeganLocksTheAsset() {
        assets();
        when(repo.teamStates(eq(2026), eq(5), any(), eq(AT))).thenReturn(Map.of(
                "KC", new TeamGameState(false, false, true, 11),
                "DEN", new TeamGameState(true, false, true, 14)));

        LineupLockService.Locked locked = service.lockedAmong(2026, 5, List.of(KC_QB, DEN_WR), List.of());

        assertThat(locked.players()).containsExactly(KC_QB);
    }
}
