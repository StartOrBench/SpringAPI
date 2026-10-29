SELECT m.matchup_id, m.home, hm.team_name AS home_name, m.away, aw.team_name AS away_name,
       m.home_points, m.away_points, m.home_projected, m.away_projected, m.result, m.settled_at
FROM fantasy_league_schedule s
JOIN schedule_matchups m ON m.schedule_id = s.schedule_id
LEFT JOIN fantasy_team_info hm ON hm.user_team_id = m.home
LEFT JOIN fantasy_team_info aw ON aw.user_team_id = m.away
WHERE s.league_id = ? AND s.season = ? AND s.week = ?
ORDER BY m.matchup_id
