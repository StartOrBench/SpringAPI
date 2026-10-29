-- The no-op update lets RETURNING give back an existing week's id too.
INSERT INTO fantasy_league_schedule (league_id, season, week) VALUES (?, ?, ?)
ON CONFLICT (league_id, season, week) DO UPDATE SET week = excluded.week
RETURNING schedule_id
