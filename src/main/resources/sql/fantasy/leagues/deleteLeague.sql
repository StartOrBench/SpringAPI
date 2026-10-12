-- Teams, rosters, schedule and matchups go with it via ON DELETE CASCADE (V19).
DELETE FROM fantasy_leagues
WHERE league_id = ?
