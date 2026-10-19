package com.example.StartOrBenchAPI.fantasy.trades;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeDto;
import com.example.StartOrBenchAPI.fantasy.trades.dto.TradeItemDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TradeRepositoryTest {

    @Mock private JdbcTemplate jdbc;
    @Mock private NamedParameterJdbcTemplate namedJdbc;
    @Mock private SqlLoader sqlLoader;

    private TradeRepository repo;

    private static final UUID TRADE = UUID.fromString("00000000-0000-0000-0000-0000000000e1");
    private static final UUID TRADE_2 = UUID.fromString("00000000-0000-0000-0000-0000000000e2");
    private static final UUID TEAM_A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID TEAM_B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID PLAYER = UUID.fromString("00000000-0000-0000-0000-0000000000a1");

    @BeforeEach
    void setUp() {
        lenient().when(sqlLoader.load(anyString())).thenReturn("");
        repo = new TradeRepository(jdbc, namedJdbc, sqlLoader);
    }

    private TradeDto header(UUID id) {
        return new TradeDto(id, 7L, TEAM_A, "A", TEAM_B, "B", TradeStatus.PENDING, null,
                OffsetDateTime.now(), null, null, List.of());
    }

    @Test
    void insertTrade_bindsLeagueTeamsProposerAndMessage() {
        UUID proposedBy = UUID.randomUUID();
        when(jdbc.queryForObject(anyString(), eq(UUID.class), eq(7L), eq(TEAM_A), eq(TEAM_B), eq(proposedBy), eq("hi")))
                .thenReturn(TRADE);

        assertThat(repo.insertTrade(7L, TEAM_A, TEAM_B, proposedBy, "hi")).isEqualTo(TRADE);
    }

    @Test
    void insertItems_batchesTradeTeamPlayerDef() {
        repo.insertItems(TRADE, List.of(new NewTradeItem(TEAM_A, PLAYER, null)));

        @SuppressWarnings("unchecked")
        ArgumentCaptor<List<Object[]>> rows = ArgumentCaptor.forClass(List.class);
        verify(jdbc).batchUpdate(anyString(), rows.capture());
        assertThat(rows.getValue().get(0)).containsExactly(TRADE, TEAM_A, PLAYER, null);
    }

    @Test
    void findById_attachesItsItems() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(TRADE))).thenReturn(List.of(header(TRADE)));
        TradeItemDto item = new TradeItemDto(TEAM_A, PLAYER, null, "Alpha", "RB");
        when(namedJdbc.query(anyString(), any(SqlParameterSource.class), any(RowMapper.class)))
                .thenReturn(List.of(new TradeRepository.ItemRow(TRADE, item)));

        Optional<TradeDto> result = repo.findById(TRADE);

        assertThat(result).isPresent();
        assertThat(result.get().items()).containsExactly(item);
    }

    @Test
    void findById_missing_returnsEmptyWithoutLoadingItems() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(TRADE))).thenReturn(List.of());

        assertThat(repo.findById(TRADE)).isEmpty();
        verify(namedJdbc, never()).query(anyString(), any(SqlParameterSource.class), any(RowMapper.class));
    }

    @Test
    void findByLeague_groupsItemsUnderTheirOwnTrade() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(7L), eq("PENDING"), eq("PENDING"), eq(10), eq(20)))
                .thenReturn(List.of(header(TRADE), header(TRADE_2)));
        TradeItemDto first = new TradeItemDto(TEAM_A, PLAYER, null, "Alpha", "RB");
        TradeItemDto second = new TradeItemDto(TEAM_B, null, UUID.randomUUID(), "KC D/ST", "DEF");
        when(namedJdbc.query(anyString(), any(SqlParameterSource.class), any(RowMapper.class)))
                .thenReturn(List.of(new TradeRepository.ItemRow(TRADE_2, second), new TradeRepository.ItemRow(TRADE, first)));

        List<TradeDto> result = repo.findByLeague(7L, TradeStatus.PENDING, 2, 10);

        assertThat(result.get(0).items()).containsExactly(first);
        assertThat(result.get(1).items()).containsExactly(second);
    }

    @Test
    void findByLeague_noStatus_bindsNullTwice() {
        when(jdbc.query(anyString(), any(RowMapper.class), eq(7L), isNull(), isNull(), eq(25), eq(0))).thenReturn(List.of());

        assertThat(repo.findByLeague(7L, null, 0, 25)).isEmpty();
    }

    @Test
    void findByLeague_rejectsBadPageOrSize() {
        assertThatThrownBy(() -> repo.findByLeague(7L, null, -1, 25)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.findByLeague(7L, null, 0, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> repo.findByLeague(7L, null, 0, 101)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void moveEntries_noEntries_doesNothing() {
        repo.moveEntries(TEAM_A, List.of());

        verify(namedJdbc, never()).update(anyString(), any(SqlParameterSource.class));
    }

    @Test
    void moveEntries_bindsDestinationAndIds() {
        repo.moveEntries(TEAM_A, List.of(1, 2));

        ArgumentCaptor<SqlParameterSource> params = ArgumentCaptor.forClass(SqlParameterSource.class);
        verify(namedJdbc).update(anyString(), params.capture());
        assertThat(params.getValue().getValue("toTeam")).isEqualTo(TEAM_A);
        assertThat(params.getValue().getValue("ids")).isEqualTo(List.of(1, 2));
    }

    @Test
    void markResponded_bindsStatusNameThenTradeId() {
        repo.markResponded(TRADE, TradeStatus.DECLINED);

        verify(jdbc).update(anyString(), eq("DECLINED"), eq(TRADE));
    }

    @Test
    void markReversed_bindsUserThenTradeId() {
        UUID by = UUID.randomUUID();
        repo.markReversed(TRADE, by);

        verify(jdbc).update(anyString(), eq(by), eq(TRADE));
    }

    @Test
    void findLaterTrade_noneReturnsEmpty() {
        when(jdbc.queryForList(anyString(), eq(UUID.class), eq(TRADE))).thenReturn(List.of());

        assertThat(repo.findLaterTrade(TRADE)).isEmpty();
    }

    @Test
    void findLaterTrade_returnsTheTrade() {
        when(jdbc.queryForList(anyString(), eq(UUID.class), eq(TRADE))).thenReturn(List.of(TRADE_2));

        assertThat(repo.findLaterTrade(TRADE)).contains(TRADE_2);
    }
}
