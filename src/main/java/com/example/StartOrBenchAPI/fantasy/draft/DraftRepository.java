package com.example.StartOrBenchAPI.fantasy.draft;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.draft.dto.AvailablePlayerDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftOrderEntryDto;
import com.example.StartOrBenchAPI.fantasy.draft.dto.DraftPickDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for drafts: the draft row, its pick order, and its picks. */
@Repository
public class DraftRepository {
    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public DraftRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.namedJdbc = new NamedParameterJdbcTemplate(jdbc);
        this.sqlLoader = sqlLoader;
    }

    /** Creates the league's draft (NOT_STARTED) and returns its id. */
    public Long insertDraft(Long leagueId, DraftType type, int rounds, OffsetDateTime scheduledAt) {
        String sql = sqlLoader.load("/fantasy/draft/insertDraft.sql");
        return jdbc.queryForObject(sql, Long.class, leagueId, type.name(), rounds, scheduledAt);
    }

    public Optional<DraftDto> findByLeague(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/draft/findByLeague.sql");
        return jdbc.query(sql, DraftDto.ROW_MAPPER, leagueId).stream().findFirst();
    }

    /** Like findByLeague but row-locks the draft until the surrounding transaction ends. */
    public Optional<DraftDto> lockByLeague(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/draft/lockByLeague.sql");
        return jdbc.query(sql, DraftDto.ROW_MAPPER, leagueId).stream().findFirst();
    }

    /** True if the league has a draft that has started (in progress or completed). */
    public boolean isDraftStarted(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/draft/isDraftStarted.sql");
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, leagueId));
    }

    public void deleteDraft(Long draftId) {
        String sql = sqlLoader.load("/fantasy/draft/deleteDraft.sql");
        jdbc.update(sql, draftId);
    }

    /** Moves the draft to IN_PROGRESS with its final round count. */
    public void markStarted(Long draftId, int rounds) {
        jdbc.update(sqlLoader.load("/fantasy/draft/setStarted.sql"), rounds, draftId);
    }

    public void markCompleted(Long draftId) {
        jdbc.update(sqlLoader.load("/fantasy/draft/setCompleted.sql"), draftId);
    }

    /** Ids of every team currently in the league. */
    public List<UUID> findTeamIds(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/draft/findTeamIds.sql");
        return jdbc.queryForList(sql, UUID.class, leagueId);
    }

    /** Replaces the draft's pick order; teamIds are in first-round order (slot 1 first). */
    public void replaceOrder(Long draftId, List<UUID> teamIds) {
        jdbc.update(sqlLoader.load("/fantasy/draft/deleteOrder.sql"), draftId);
        String insert = sqlLoader.load("/fantasy/draft/insertOrder.sql");
        List<Object[]> rows = new java.util.ArrayList<>();
        for (int i = 0; i < teamIds.size(); i++) {
            rows.add(new Object[]{draftId, i + 1, teamIds.get(i)});
        }
        jdbc.batchUpdate(insert, rows);
    }

    public List<DraftOrderEntryDto> findOrder(Long draftId) {
        String sql = sqlLoader.load("/fantasy/draft/findOrder.sql");
        return jdbc.query(sql, DraftOrderEntryDto.ROW_MAPPER, draftId);
    }

    /** Creates every (still unmade) pick of the draft. */
    public void insertPicks(Long draftId, List<PickSlot> picks) {
        String sql = sqlLoader.load("/fantasy/draft/insertPick.sql");
        List<Object[]> rows = picks.stream()
                .map(p -> new Object[]{draftId, p.pickNo(), p.round(), p.slot(), p.teamId()})
                .toList();
        jdbc.batchUpdate(sql, rows);
    }

    /** Made picks with a pick number above afterPick, in draft order. */
    public List<DraftPickDto> findPicks(Long draftId, int afterPick) {
        String sql = sqlLoader.load("/fantasy/draft/findPicks.sql");
        return jdbc.query(sql, DraftPickDto.ROW_MAPPER, draftId, afterPick);
    }

    /** The pick on the clock, or empty if every pick has been made. */
    public Optional<DraftPickDto> findCurrentPick(Long draftId) {
        String sql = sqlLoader.load("/fantasy/draft/findCurrentPick.sql");
        return jdbc.query(sql, DraftPickDto.ROW_MAPPER, draftId).stream().findFirst();
    }

    /** The user who owns the team, or empty if the team has no linked user. */
    public Optional<UUID> findTeamOwner(UUID teamId) {
        String sql = sqlLoader.load("/fantasy/draft/findTeamOwner.sql");
        return jdbc.queryForList(sql, UUID.class, teamId).stream().filter(java.util.Objects::nonNull).findFirst();
    }

    /** True if the player is active and plays a lineup position (QB, RB, WR, TE, K). */
    public boolean playerIsDraftable(UUID playerId) {
        String sql = sqlLoader.load("/fantasy/draft/playerIsDraftable.sql");
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, playerId));
    }

    public boolean defenseExists(UUID defId) {
        String sql = sqlLoader.load("/fantasy/draft/defenseExists.sql");
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, defId));
    }

    /** True if the player/defense is already picked in this draft or on any roster in the league. */
    public boolean isTaken(Long draftId, Long leagueId, UUID playerId, UUID defId) {
        String sql = sqlLoader.load("/fantasy/draft/isTaken.sql");
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("draftId", draftId)
                .addValue("leagueId", leagueId)
                .addValue("playerId", playerId == null ? null : playerId.toString())
                .addValue("defId", defId == null ? null : defId.toString());
        return Boolean.TRUE.equals(namedJdbc.queryForObject(sql, params, Boolean.class));
    }

    /** Fills in a scheduled pick. */
    public void makePick(Long draftId, int pickNo, UUID playerId, UUID defId, UUID pickedBy) {
        String sql = sqlLoader.load("/fantasy/draft/makePick.sql");
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("draftId", draftId)
                .addValue("pickNo", pickNo)
                .addValue("playerId", playerId == null ? null : playerId.toString())
                .addValue("defId", defId == null ? null : defId.toString())
                .addValue("pickedBy", pickedBy);
        namedJdbc.update(sql, params);
    }

    /** Puts a drafted player or defense on the team's roster, on the bench. */
    public void addToRoster(UUID teamId, UUID playerId, UUID defId) {
        String sql = sqlLoader.load("/fantasy/draft/addToRoster.sql");
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("rosterId", teamId)
                .addValue("playerId", playerId == null ? null : playerId.toString())
                .addValue("defId", defId == null ? null : defId.toString());
        namedJdbc.update(sql, params);
    }

    /** Picks not yet made. */
    public int countRemaining(Long draftId) {
        String sql = sqlLoader.load("/fantasy/draft/countRemaining.sql");
        Integer count = jdbc.queryForObject(sql, Integer.class, draftId);
        return count == null ? 0 : count;
    }

    /**
     * Draftable players and defenses not yet taken, best first by the given season's fantasy points.
     * position null = all of QB/RB/WR/TE/K/DEF. Throws IllegalArgumentException if page or size are out of range.
     */
    public List<AvailablePlayerDto> findAvailable(int season, String position, Long draftId, Long leagueId, int page, int size) {
        if (page < 0) throw new IllegalArgumentException("Page must be >= 0");
        if (size <= 0 || size > 100) throw new IllegalArgumentException("Size must be between 1 and 100");

        String sql = sqlLoader.load("/fantasy/draft/available.sql");
        MapSqlParameterSource params = new MapSqlParameterSource()
                .addValue("season", season)
                .addValue("position", position)
                .addValue("draftId", draftId)
                .addValue("leagueId", leagueId)
                .addValue("limit", size)
                .addValue("offset", page * size);
        return namedJdbc.query(sql, params, AvailablePlayerDto.ROW_MAPPER);
    }
}
