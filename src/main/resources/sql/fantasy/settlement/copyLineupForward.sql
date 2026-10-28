-- The next week starts with this week's lineup. Rows already there (e.g. an owner edited next week early) win.
INSERT INTO fantasy_lineup_weekly (team_id, season, week, player_id, def_id, is_starter)
SELECT w.team_id, w.season, w.week + 1, w.player_id, w.def_id, w.is_starter
FROM fantasy_lineup_weekly w
JOIN fantasy_team_info t ON t.user_team_id = w.team_id
WHERE t.league_id = ? AND w.season = ? AND w.week = ?
ON CONFLICT DO NOTHING
