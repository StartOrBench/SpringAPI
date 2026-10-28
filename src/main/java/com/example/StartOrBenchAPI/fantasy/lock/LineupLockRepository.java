package com.example.StartOrBenchAPI.fantasy.lock;

import com.example.StartOrBenchAPI.config.SqlLoader;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Data access for the lineup lock: the database clock, which NFL team each asset plays for, and the scoreboard. */
@Repository
public class LineupLockRepository {
    /** An asset (player or defense) and the NFL team it plays for. */
    public record AssetTeam(UUID playerId, UUID defId, String nflTeam) {}

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;

    public LineupLockRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
    }

    /** The database's now(): the only clock the lock uses (fixed for the length of a transaction). */
    public OffsetDateTime dbNow() {
        return jdbc.queryForObject(sqlLoader.load("/fantasy/lock/dbNow.sql"), OffsetDateTime.class);
    }

    public List<AssetTeam> assetTeams(Collection<UUID> playerIds, Collection<UUID> defIds) {
        // an empty IN () is invalid SQL; a random uuid matches nothing
        Collection<UUID> players = playerIds.isEmpty() ? List.of(UUID.randomUUID()) : playerIds;
        Collection<UUID> defs = defIds.isEmpty() ? List.of(UUID.randomUUID()) : defIds;
        return namedJdbc.query(sqlLoader.load("/fantasy/lock/assetTeams.sql"),
                new MapSqlParameterSource().addValue("playerIds", players).addValue("defIds", defs),
                (rs, i) -> new AssetTeam(rs.getObject("player_id", UUID.class), rs.getObject("def_id", UUID.class),
                        rs.getString("nfl_team")));
    }

    public Map<String, TeamGameState> teamStates(int season, int week, Collection<String> nflTeams, OffsetDateTime at) {
        Map<String, TeamGameState> out = new HashMap<>();
        if (nflTeams.isEmpty()) {
            return out;
        }
        namedJdbc.query(sqlLoader.load("/fantasy/lock/teamStates.sql"),
                new MapSqlParameterSource().addValue("season", season).addValue("week", week)
                        .addValue("teams", nflTeams).addValue("at", at),
                rs -> {
                    out.put(rs.getString("team_key"), new TeamGameState(rs.getBoolean("has_game"),
                            rs.getBoolean("started"), rs.getBoolean("week_started"),
                            rs.getObject("bye_week", Integer.class)));
                });
        return out;
    }
}
