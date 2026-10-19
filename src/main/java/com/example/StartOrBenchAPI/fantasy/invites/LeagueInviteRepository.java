package com.example.StartOrBenchAPI.fantasy.invites;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.invites.dto.LeagueInviteDto;
import com.example.StartOrBenchAPI.fantasy.invites.dto.PendingInviteDto;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Data access for league invites. */
@Repository
public class LeagueInviteRepository {
    private final JdbcTemplate jdbc;
    private final SqlLoader sqlLoader;

    public LeagueInviteRepository(JdbcTemplate jdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.sqlLoader = sqlLoader;
    }

    /** Inserts a PENDING invite and returns its id. */
    public UUID insert(Long leagueId, UUID invitedBy, UUID invitedUser) {
        String sql = sqlLoader.load("/fantasy/invites/insertInvite.sql");
        return jdbc.queryForObject(sql, UUID.class, leagueId, invitedBy, invitedUser);
    }

    /** Returns the invite, or empty if it doesn't exist. */
    public Optional<LeagueInviteDto> findById(UUID inviteId) {
        String sql = sqlLoader.load("/fantasy/invites/findById.sql");
        return jdbc.query(sql, LeagueInviteDto.ROW_MAPPER, inviteId).stream().findFirst();
    }

    /** Like findById but row-locks the invite until the surrounding transaction ends. */
    public Optional<LeagueInviteDto> lockById(UUID inviteId) {
        String sql = sqlLoader.load("/fantasy/invites/lockById.sql");
        return jdbc.query(sql, LeagueInviteDto.ROW_MAPPER, inviteId).stream().findFirst();
    }

    /** Every invite sent for the league, newest first, whatever its status. */
    public List<LeagueInviteDto> findByLeague(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/invites/findByLeague.sql");
        return jdbc.query(sql, LeagueInviteDto.ROW_MAPPER, leagueId);
    }

    /** The user's PENDING invites, newest first. */
    public List<PendingInviteDto> findPendingForUser(UUID userId) {
        String sql = sqlLoader.load("/fantasy/invites/findPendingForUser.sql");
        return jdbc.query(sql, PendingInviteDto.ROW_MAPPER, userId);
    }

    /** True if the user already has a PENDING invite to the league. */
    public boolean existsPending(Long leagueId, UUID invitedUser) {
        String sql = sqlLoader.load("/fantasy/invites/existsPending.sql");
        return Boolean.TRUE.equals(jdbc.queryForObject(sql, Boolean.class, leagueId, invitedUser));
    }

    /** Moves the invite to a new status and stamps responded_at. */
    public void setStatus(UUID inviteId, InviteStatus status) {
        String sql = sqlLoader.load("/fantasy/invites/setStatus.sql");
        jdbc.update(sql, status.name(), inviteId);
    }

    /**
     * Row-locks the league and returns its num_teams, so concurrent accepts for one league run one
     * at a time and can't both take the last slot. Empty if the league no longer exists.
     */
    public Optional<Integer> lockLeagueSlots(Long leagueId) {
        String sql = sqlLoader.load("/fantasy/invites/lockLeagueSlots.sql");
        return jdbc.queryForList(sql, Integer.class, leagueId).stream().findFirst();
    }
}
