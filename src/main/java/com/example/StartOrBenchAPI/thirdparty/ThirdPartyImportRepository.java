package com.example.StartOrBenchAPI.thirdparty;

import com.example.StartOrBenchAPI.config.SqlLoader;
import com.example.StartOrBenchAPI.fantasy.ruleset.RosterConfig;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedLeagueDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedRosterPlayerDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ImportedTeamDto;
import com.example.StartOrBenchAPI.thirdparty.dto.ResolvedPlayerId;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/** Writes a fetched third-party league into fantasy_leagues, fantasy_team_info and fantasy_rosters. */
@Repository
public class ThirdPartyImportRepository {

    private final JdbcTemplate jdbc;
    private final NamedParameterJdbcTemplate namedJdbc;
    private final SqlLoader sqlLoader;
    private final ObjectMapper objectMapper;

    public ThirdPartyImportRepository(JdbcTemplate jdbc, NamedParameterJdbcTemplate namedJdbc, SqlLoader sqlLoader,
                                      ObjectMapper objectMapper) {
        this.jdbc = jdbc;
        this.namedJdbc = namedJdbc;
        this.sqlLoader = sqlLoader;
        this.objectMapper = objectMapper;
    }

    /**
     * Maps provider player ids onto ours: numeric ids through nfl_player_id_link (sleeper_id or espn_id),
     * team abbreviations through nfl_defenses. Ids that match neither (empty slots, players we don't track)
     * are left out of the result.
     */
    public Map<String, ResolvedPlayerId> resolvePlayers(String provider, Collection<String> providerPlayerIds) {
        List<Long> numericIds = providerPlayerIds.stream()
                .filter(id -> id.chars().allMatch(Character::isDigit) && !id.isEmpty())
                .map(Long::valueOf)
                .distinct()
                .toList();

        Map<Long, UUID> players = new HashMap<>();
        if (!numericIds.isEmpty()) {
            String sql = sqlLoader.load("espn".equals(provider)
                    ? "/thirdparty/resolveEspnIds.sql"
                    : "/thirdparty/resolveSleeperIds.sql");
            namedJdbc.query(sql, new MapSqlParameterSource("ids", numericIds),
                            (rs, rowNum) -> Map.entry(rs.getLong("provider_id"), rs.getObject("player_id", UUID.class)))
                    .forEach(e -> players.put(e.getKey(), e.getValue()));
        }

        Map<String, UUID> defenses = new HashMap<>();
        jdbc.query(sqlLoader.load("/thirdparty/findDefenses.sql"),
                        (rs, rowNum) -> Map.entry(rs.getString("team_abbr"), rs.getObject("def_id", UUID.class)))
                .forEach(e -> defenses.put(e.getKey(), e.getValue()));

        Map<String, ResolvedPlayerId> resolved = new HashMap<>();
        for (String id : providerPlayerIds) {
            UUID playerId = !id.isEmpty() && id.chars().allMatch(Character::isDigit) ? players.get(Long.valueOf(id)) : null;
            UUID defId = playerId == null ? defenses.get(id) : null;
            if (playerId != null || defId != null) {
                resolved.put(id, new ResolvedPlayerId(playerId, defId));
            }
        }
        return resolved;
    }

    /** The league's provider team ids mapped to our user_team_ids. */
    public Map<Integer, UUID> teamIdsByProviderId(long leagueId) {
        Map<Integer, UUID> ids = new HashMap<>();
        jdbc.query(sqlLoader.load("/thirdparty/teamIdsByProviderId.sql"),
                        (rs, rowNum) -> Map.entry(rs.getInt("provider_team_id"), rs.getObject("user_team_id", UUID.class)),
                        leagueId)
                .forEach(e -> ids.put(e.getKey(), e.getValue()));
        return ids;
    }

    /**
     * Imports one league top-down in one transaction: seed the league (first time only, apart from filling in a
     * missing slot layout), relink the user,
     * upsert every team's standings, and replace every team's roster. The team owned by providerUserId is
     * linked to userId. Players missing from resolvedPlayers are dropped.
     *
     * @return our league_id
     */
    @Transactional
    public long importLeague(UUID userId, String provider, String providerUserId, ImportedLeagueDto league,
                             Map<String, ResolvedPlayerId> resolvedPlayers) {
        namedJdbc.update(sqlLoader.load("/thirdparty/import/insertLeague.sql"), new MapSqlParameterSource()
                .addValue("externalId", league.externalId())
                .addValue("provider", provider)
                .addValue("season", league.season())
                .addValue("leagueName", league.leagueName())
                // reached through the user's own account, so the league is private by definition
                .addValue("visibility", "PRIVATE")
                .addValue("joinPolicy", "COMMISSIONER_INVITE")
                .addValue("rosterSize", league.rosterSize())
                .addValue("numTeams", league.numTeams())
                .addValue("currentWeek", league.currentWeek())
                .addValue("leagueRules", leagueRulesJson(league.roster()))
                .addValue("draftId", league.draftId()));

        long leagueId = Objects.requireNonNull(namedJdbc.queryForObject(
                sqlLoader.load("/thirdparty/import/findLeagueId.sql"),
                new MapSqlParameterSource()
                        .addValue("provider", provider)
                        .addValue("externalId", league.externalId())
                        .addValue("season", league.season()),
                Long.class));

        namedJdbc.update(sqlLoader.load("/thirdparty/import/unlinkUser.sql"), new MapSqlParameterSource()
                .addValue("leagueId", leagueId)
                .addValue("userId", userId));

        String upsertTeam = sqlLoader.load("/thirdparty/import/upsertTeam.sql");
        List<SqlParameterSource> clears = new ArrayList<>();
        List<SqlParameterSource> inserts = new ArrayList<>();
        for (ImportedTeamDto team : league.teams()) {
            UUID rosterId = namedJdbc.queryForObject(upsertTeam, new MapSqlParameterSource()
                    .addValue("leagueId", leagueId)
                    .addValue("userId", Objects.equals(team.providerUserId(), providerUserId) ? userId : null)
                    .addValue("providerTeamId", team.providerTeamId())
                    .addValue("totPoints", team.totPoints())
                    .addValue("wins", team.wins())
                    .addValue("losses", team.losses())
                    .addValue("teamName", team.teamName())
                    .addValue("ownerName", team.ownerName()), UUID.class);

            // every team is cleared, even one with no resolved players, so released players don't linger
            clears.add(new MapSqlParameterSource("rosterId", rosterId));
            for (ImportedRosterPlayerDto player : team.roster()) {
                ResolvedPlayerId resolved = resolvedPlayers.get(player.providerPlayerId());
                if (resolved == null) {
                    continue;
                }
                inserts.add(new MapSqlParameterSource()
                        .addValue("rosterId", rosterId)
                        .addValue("playerId", resolved.playerId())
                        .addValue("defId", resolved.defId())
                        .addValue("isStarter", player.isStarter()));
            }
        }

        namedJdbc.batchUpdate(sqlLoader.load("/upserts/fantasy_rosters_clear.sql"), clears.toArray(SqlParameterSource[]::new));
        namedJdbc.batchUpdate(sqlLoader.load("/upserts/fantasy_rosters_insert.sql"), inserts.toArray(SqlParameterSource[]::new));
        return leagueId;
    }

    /** The roster half of a RulesetV1 (imports carry no scoring we use), or {} when the provider sent no slots. */
    String leagueRulesJson(RosterConfig roster) {
        if (roster == null) {
            return "{}";
        }
        Map<String, Object> rules = new LinkedHashMap<>();
        rules.put("schemaVersion", 1);
        rules.put("roster", roster);
        try {
            return objectMapper.writeValueAsString(rules);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Couldn't serialize roster config", e);
        }
    }
}
