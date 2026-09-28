package com.example.StartOrBenchAPI.stats.projections;

import com.example.StartOrBenchAPI.stats.projections.dto.PlayerProjectionUpsertDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NflPlayerProjectionServiceTest {

    @Mock private NflPlayerProjectionRepository repo;

    private NflPlayerProjectionService service;

    private static final UUID PLAYER_ID = UUID.fromString("00000000-0000-0000-0000-000000000001");

    @BeforeEach
    void setUp() {
        service = new NflPlayerProjectionService(repo);
    }

    @Test
    void upsertProjections_projectionOnlyRow_upsertsBatch() {
        List<PlayerProjectionUpsertDto> rows = List.of(
                new PlayerProjectionUpsertDto(PLAYER_ID, 2026, 5, new BigDecimal("18.4"), null));
        when(repo.upsertBatch(rows)).thenReturn(1);

        int result = service.upsertProjections(rows);

        assertThat(result).isEqualTo(1);
    }

    @Test
    void upsertProjections_actualOnlyRow_upsertsBatch() {
        List<PlayerProjectionUpsertDto> rows = List.of(
                new PlayerProjectionUpsertDto(PLAYER_ID, 2026, 4, null, new BigDecimal("21.9")));
        when(repo.upsertBatch(rows)).thenReturn(1);

        assertThat(service.upsertProjections(rows)).isEqualTo(1);
    }

    @Test
    void upsertProjections_rowMissingBothFields_throwsWithoutCallingRepo() {
        List<PlayerProjectionUpsertDto> rows = List.of(
                new PlayerProjectionUpsertDto(PLAYER_ID, 2026, 5, null, null));

        assertThatThrownBy(() -> service.upsertProjections(rows))
                .isInstanceOf(IllegalArgumentException.class);
        verify(repo, never()).upsertBatch(rows);
    }
}
