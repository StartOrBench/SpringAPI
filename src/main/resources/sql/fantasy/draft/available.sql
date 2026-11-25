-- Draftable pool for a league, best first. Ranked by the given (prior) season's regular-season fantasy
-- points; players with none (rookies) and defenses sort after, by name. Excludes anything already picked in
-- this draft or on a roster in the league. position null = every position.
WITH pts AS (
    SELECT player_id, ROUND(SUM(fantasy_points), 2) AS points
    FROM nfl_player_weekly_stats
    WHERE season = :season AND season_type = 'REG'
    GROUP BY player_id
),
-- A player can have more than one historical row (one per ESPN injury_id); only the most
-- recently updated one reflects their current status.
latest_injury AS (
    SELECT DISTINCT ON (player_id) player_id, status AS injury_status
    FROM nfl_player_injuries
    ORDER BY player_id, updated_at DESC
)
SELECT * FROM (
    SELECT p.player_id, CAST(NULL AS uuid) AS def_id, p.full_name AS name, p.position, p.team_key AS team,
           pts.points, li.injury_status
    FROM nfl_player_info p
    LEFT JOIN pts ON pts.player_id = p.player_id
    LEFT JOIN latest_injury li ON li.player_id = p.player_id
    WHERE p.active = true
      AND p.position IN ('QB', 'RB', 'WR', 'TE', 'K')
      AND (CAST(:position AS text) IS NULL OR p.position = CAST(:position AS text))
      AND NOT EXISTS (SELECT 1 FROM draft_picks dp WHERE dp.draft_id = :draftId AND dp.player_id = p.player_id)
      AND NOT EXISTS (SELECT 1 FROM fantasy_rosters r
                      JOIN fantasy_team_info t ON t.user_team_id = r.roster_id
                      WHERE t.league_id = :leagueId AND r.player_id = p.player_id)
    UNION ALL
    -- A defense has no injury report, so its status is always null.
    SELECT CAST(NULL AS uuid), d.def_id, t.full_name || ' D/ST', 'DEF', d.team_abbr, CAST(NULL AS numeric),
           CAST(NULL AS text)
    FROM nfl_defenses d
    JOIN nfl_team_info t ON t.team_key = d.team_abbr
    WHERE (CAST(:position AS text) IS NULL OR CAST(:position AS text) = 'DEF')
      AND NOT EXISTS (SELECT 1 FROM draft_picks dp WHERE dp.draft_id = :draftId AND dp.def_id = d.def_id)
      AND NOT EXISTS (SELECT 1 FROM fantasy_rosters r
                      JOIN fantasy_team_info tt ON tt.user_team_id = r.roster_id
                      WHERE tt.league_id = :leagueId AND r.def_id = d.def_id)
) pool
ORDER BY points DESC NULLS LAST, name, COALESCE(player_id, def_id)
LIMIT :limit OFFSET :offset
