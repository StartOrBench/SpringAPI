package com.example.StartOrBenchAPI.fantasy.events;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.events.dto.LeagueEventDto;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeagueEventRepositoryTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private SqlLoader sqlLoader;

    private LeagueEventRepository repo;

    private static final UUID ACTOR = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID SUBJECT = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @BeforeEach
    void setUp() {
        lenient().when(sqlLoader.load(anyString())).thenReturn("");
        repo = new LeagueEventRepository(jdbc, sqlLoader, new ObjectMapper());
    }

    @Test
    void record_insertsTypeNameFlagAndJsonPayload() {
        repo.record(7L, LeagueEventType.INVITE_SENT, ACTOR, SUBJECT, true, Map.of("inviteeUsername", "bob"));

        verify(jdbc).update(anyString(), eq(7L), eq("INVITE_SENT"), eq(ACTOR), eq(SUBJECT), eq(true),
                eq("{\"inviteeUsername\":\"bob\"}"));
    }

    @Test
    void findByLeague_bindsFlagLimitAndOffset() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(7L), eq(false), eq(10), eq(20)))
                .thenReturn(List.of());

        assertThat(repo.findByLeague(7L, false, 2, 10)).isEmpty();
        verify(jdbc).query(anyString(), any(RowMapper.class), eq(7L), eq(false), eq(10), eq(20));
    }

    @Test
    void findByLeague_rejectsBadPageOrSize() {
        assertThatThrownBy(() -> repo.findByLeague(7L, true, -1, 25)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.findByLeague(7L, true, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.findByLeague(7L, true, 0, 101)).isInstanceOf(IllegalArgumentException.class);
    }
}
