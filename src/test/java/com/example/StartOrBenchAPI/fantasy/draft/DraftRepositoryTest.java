package com.example.StartOrBenchAPI.fantasy.draft;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DraftRepositoryTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private SqlLoader sqlLoader;

    private DraftRepository repo;

    private static final UUID TEAM_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID TEAM_B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");

    @BeforeEach
    void setUp() {
        lenient().when(sqlLoader.load(anyString())).thenReturn("");
        repo = new DraftRepository(jdbc, sqlLoader);
    }

    @Test
    void insertDraft_bindsLeagueTypeRoundsAndSchedule() {
        OffsetDateTime when = OffsetDateTime.now();
        when(jdbc.queryForObject(anyString(), eq(Long.class), eq(7L), eq("LINEAR"), eq(15), eq(when))).thenReturn(3L);

        assertThat(repo.insertDraft(7L, DraftType.LINEAR, 15, when)).isEqualTo(3L);
    }

    @Test
    void findByLeague_missing_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(7L))).thenReturn(List.of());

        assertThat(repo.findByLeague(7L)).isEmpty();
    }

    @Test
    void isDraftStarted_mapsResult() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(7L))).thenReturn(true);

        assertThat(repo.isDraftStarted(7L)).isTrue();
    }

    @Test
    void replaceOrder_clearsThenInsertsOneBasedSlotsInGivenOrder() {
        repo.replaceOrder(3L, List.of(TEAM_B, TEAM_A));

        verify(jdbc).update(anyString(), eq(3L));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object[]>> rows = ArgumentCaptor.forClass(List.class);
        verify(jdbc).batchUpdate(anyString(), rows.capture());
        assertThat(rows.getValue().get(0)).containsExactly(3L, 1, TEAM_B);
        assertThat(rows.getValue().get(1)).containsExactly(3L, 2, TEAM_A);
    }

    @Test
    void insertPicks_batchesDraftPickRoundSlotTeam() {
        repo.insertPicks(3L, List.of(new PickSlot(1, 1, 1, TEAM_A), new PickSlot(2, 1, 2, TEAM_B)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object[]>> rows = ArgumentCaptor.forClass(List.class);
        verify(jdbc).batchUpdate(anyString(), rows.capture());
        assertThat(rows.getValue()).hasSize(2);
        assertThat(rows.getValue().get(1)).containsExactly(3L, 2, 1, 2, TEAM_B);
    }

    @Test
    void findTeamOwner_teamWithoutUser_returnsEmpty() {
        when(jdbc.queryForList(anyString(), eq(UUID.class), eq(TEAM_A)))
                .thenReturn(java.util.Collections.singletonList(null));

        assertThat(repo.findTeamOwner(TEAM_A)).isEqualTo(Optional.empty());
    }

    @Test
    void findAvailable_rejectsBadPageOrSize() {
        assertThatThrownBy(() -> repo.findAvailable(2025, null, 1L, 7L, -1, 25)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.findAvailable(2025, null, 1L, 7L, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.findAvailable(2025, null, 1L, 7L, 0, 101)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void countRemaining_nullTreatedAsZero() {
        when(jdbc.queryForObject(anyString(), eq(Integer.class), eq(3L))).thenReturn(null);

        assertThat(repo.countRemaining(3L)).isZero();
    }

    @Test
    void markStarted_bindsRoundsThenDraftId() {
        repo.markStarted(3L, 15);

        verify(jdbc).update(anyString(), eq(15), eq(3L));
    }
}
