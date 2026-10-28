SELECT count(*)
FROM fantasy_lineup_weekly w
JOIN fantasy_team_info t ON t.user_team_id = w.team_id
WHERE t.league_id = ? AND w.season = ? AND w.week = ?
