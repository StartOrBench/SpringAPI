SELECT player_id, def_id, is_starter
FROM fantasy_lineup_weekly
WHERE team_id = ? AND season = ? AND week = ?
