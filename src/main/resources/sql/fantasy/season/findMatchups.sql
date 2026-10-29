-- Projected totals are summed on read from each side's current starters and our own projections for the week, and
-- only for games not yet settled (the current and future weeks); null when none of the starters has a projection.
SELECT m.matchup_id, m.home, hm.team_name AS home_name, m.away, aw.team_name AS away_name,
       m.home_points, m.away_points,
       CASE WHEN m.settled_at IS NULL THEN hp.projected END AS home_projected,
       CASE WHEN m.settled_at IS NULL THEN ap.projected END AS away_projected,
       m.result, m.settled_at
FROM fantasy_league_schedule s
JOIN schedule_matchups m ON m.schedule_id = s.schedule_id
LEFT JOIN fantasy_team_info hm ON hm.user_team_id = m.home
LEFT JOIN fantasy_team_info aw ON aw.user_team_id = m.away
LEFT JOIN LATERAL (
    SELECT sum(p.proj_points) AS projected
    FROM fantasy_rosters r
    JOIN nfl_player_projected_stats p ON p.player_id = r.player_id AND p.season = s.season AND p.week = s.week
    WHERE r.roster_id = m.home AND r.is_starter
) hp ON true
LEFT JOIN LATERAL (
    SELECT sum(p.proj_points) AS projected
    FROM fantasy_rosters r
    JOIN nfl_player_projected_stats p ON p.player_id = r.player_id AND p.season = s.season AND p.week = s.week
    WHERE r.roster_id = m.away AND r.is_starter
) ap ON true
WHERE s.league_id = ? AND s.season = ? AND s.week = ?
ORDER BY m.matchup_id
