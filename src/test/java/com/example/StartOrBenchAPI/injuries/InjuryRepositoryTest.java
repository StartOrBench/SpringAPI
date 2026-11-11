package com.example.StartOrBenchAPI.injuries;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.injuries.dto.InjuryDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class InjuryRepositoryTest {

    @Mock private NamedParameterJdbcTemplate namedJdbc;
    @Mock private SqlLoader sqlLoader;

    private InjuryRepository repo;

    private static final UUID P1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID P2 = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @BeforeEach
    void setUp() {
        when(sqlLoader.load("/upserts/nfl_player_injuries.sql")).thenReturn("UPSERT");
        repo = new InjuryRepository(namedJdbc, sqlLoader);
    }

    @Test
    void upsertInjuries_returnsRowsActuallyWritten() {
        when(namedJdbc.batchUpdate(eq("UPSERT"), any(SqlParameterSource[].class))).thenReturn(new int[]{1, 0, 1});

        assertThat(repo.upsertInjuries(List.of(
                new InjuryDto(1L, P1, "Out", null, null, null),
                new InjuryDto(2L, P1, "Out", null, null, null),
                new InjuryDto(3L, P2, "Out", null, null, null)))).isEqualTo(2);
    }

    @Test
    void upsertInjuries_bindsEveryRowByName() {
        when(namedJdbc.batchUpdate(eq("UPSERT"), any(SqlParameterSource[].class))).thenReturn(new int[]{1, 1});

        int written = repo.upsertInjuries(List.of(
                new InjuryDto(10L, P1, "Questionable", "short", "long", "espn"),
                new InjuryDto(20L, P2, "Out", null, null, null)));

        assertThat(written).isEqualTo(2);
        ArgumentCaptor<SqlParameterSource[]> batch = ArgumentCaptor.forClass(SqlParameterSource[].class);
        verify(namedJdbc).batchUpdate(eq("UPSERT"), batch.capture());
        SqlParameterSource[] params = batch.getValue();
        assertThat(params).hasSize(2);

        assertThat(params[0].getValue("injuryId")).isEqualTo(10L);
        assertThat(params[0].getValue("playerId")).isEqualTo(P1);
        assertThat(params[0].getValue("status")).isEqualTo("Questionable");
        assertThat(params[0].getValue("shortNews")).isEqualTo("short");
        assertThat(params[0].getValue("longNews")).isEqualTo("long");
        assertThat(params[0].getValue("source")).isEqualTo("espn");

        assertThat(params[1].getValue("injuryId")).isEqualTo(20L);
        assertThat(params[1].getValue("playerId")).isEqualTo(P2);
        assertThat(params[1].getValue("status")).isEqualTo("Out");
        assertThat(params[1].hasValue("shortNews")).isTrue();
        assertThat(params[1].getValue("shortNews")).isNull();
        assertThat(params[1].getValue("longNews")).isNull();
        assertThat(params[1].getValue("source")).isNull();
    }
}
