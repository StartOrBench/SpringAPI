package com.example.StartOrBenchAPI.fantasy.invites;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.invites.dto.LeagueInviteDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeagueInviteRepositoryTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private SqlLoader sqlLoader;

    private LeagueInviteRepository repo;

    private static final UUID INVITE = UUID.fromString("00000000-0000-0000-0000-0000000000a1");
    private static final UUID COMMISSIONER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID INVITEE = UUID.fromString("00000000-0000-0000-0000-000000000002");

    @BeforeEach
    void setUp() {
        when(sqlLoader.load(anyString())).thenReturn("");
        repo = new LeagueInviteRepository(jdbc, sqlLoader);
    }

    private static final LeagueInviteDto INVITE_DTO = new LeagueInviteDto(INVITE, 7L, INVITEE, "bob", COMMISSIONER,
            InviteStatus.PENDING, OffsetDateTime.now(), null);

    private LeagueInviteDto invite() {
        return INVITE_DTO;
    }

    @Test
    void insert_returnsNewInviteId() {
        when(jdbc.queryForObject(anyString(), eq(UUID.class), eq(7L), eq(COMMISSIONER), eq(INVITEE)))
                .thenReturn(INVITE);

        assertThat(repo.insert(7L, COMMISSIONER, INVITEE)).isEqualTo(INVITE);
    }

    @Test
    void findById_found_returnsInvite() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(INVITE))).thenReturn(List.of(invite()));

        assertThat(repo.findById(INVITE)).contains(invite());
    }

    @Test
    void lockById_missing_returnsEmpty() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(INVITE))).thenReturn(List.of());

        assertThat(repo.lockById(INVITE)).isEmpty();
    }

    @Test
    void existsPending_mapsResult() {
        when(jdbc.queryForObject(anyString(), eq(Boolean.class), eq(7L), eq(INVITEE))).thenReturn(true);

        assertThat(repo.existsPending(7L, INVITEE)).isTrue();
    }

    @Test
    void setStatus_bindsStatusNameThenInviteId() {
        repo.setStatus(INVITE, InviteStatus.REVOKED);

        verify(jdbc).update(anyString(), eq("REVOKED"), eq(INVITE));
    }

    @Test
    void lockLeagueSlots_returnsNumTeams() {
        when(jdbc.queryForList(anyString(), eq(Integer.class), eq(7L))).thenReturn(List.of(12));

        assertThat(repo.lockLeagueSlots(7L)).isEqualTo(Optional.of(12));
    }

    @Test
    void lockLeagueSlots_noLeague_returnsEmpty() {
        when(jdbc.queryForList(anyString(), eq(Integer.class), eq(7L))).thenReturn(List.of());

        assertThat(repo.lockLeagueSlots(7L)).isEmpty();
    }
}
