-- Copies the team's roster, with each entry's starter flag, into that week's lineup.
INSERT INTO fantasy_lineup_weekly (team_id, season, week, player_id, def_id, is_starter)
SELECT roster_id, ?, ?, player_id, def_id, is_starter
FROM fantasy_rosters
WHERE roster_id = ?
